package cm.allgo.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** Pool JDBC borne pour PostgreSQL, sans fuite d'identifiants. */
public final class DbPool implements AutoCloseable {
    private final String jdbcUrl;
    private final String user;
    private final String password;
    private final ArrayBlockingQueue<Connection> idle;
    private final Semaphore permits;
    private volatile boolean closed;

    public DbPool(String jdbcUrl, String user, String password, int maxConnections) {
        this.jdbcUrl = jdbcUrl;
        this.user = user;
        this.password = password;
        this.idle = new ArrayBlockingQueue<>(maxConnections);
        this.permits = new Semaphore(maxConnections);
    }

    public Connection borrow() throws SQLException {
        if (closed) throw new SQLException("Pool closed");
        try {
            if (!permits.tryAcquire(5, TimeUnit.SECONDS)) {
                throw new SQLException("Database pool exhausted");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new SQLException("Interrupted while waiting for DB connection", ex);
        }
        boolean handedOff = false;
        try {
            Connection conn = idle.poll();
            while (conn != null) {
                if (isHealthy(conn)) {
                    handedOff = true;
                    return conn;
                }
                closeQuietly(conn);
                conn = idle.poll();
            }
            Connection created = openNew();
            handedOff = true;
            return created;
        } finally {
            if (!handedOff) permits.release();
        }
    }

    public void release(Connection conn) {
        if (conn == null) return;
        try {
            if (closed) {
                closeQuietly(conn);
                return;
            }
            try {
                if (!conn.getAutoCommit()) {
                    conn.rollback();
                    conn.setAutoCommit(true);
                }
                if (!idle.offer(conn)) {
                    closeQuietly(conn);
                }
            } catch (SQLException ex) {
                closeQuietly(conn);
            }
        } finally {
            permits.release();
        }
    }

    public <T> T withConnection(SqlFunction<Connection, T> fn) throws SQLException {
        Connection conn = borrow();
        try {
            return fn.apply(conn);
        } finally {
            release(conn);
        }
    }

    public <T> T inTransaction(SqlFunction<Connection, T> fn) throws SQLException {
        Connection conn = borrow();
        try {
            conn.setAutoCommit(false);
            T result = fn.apply(conn);
            conn.commit();
            return result;
        } catch (Throwable ex) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            if (ex instanceof SQLException) throw (SQLException) ex;
            if (ex instanceof RuntimeException) throw (RuntimeException) ex;
            throw new SQLException("Transaction aborted", ex);
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
            release(conn);
        }
    }

    @FunctionalInterface
    public interface SqlFunction<A, R> {
        R apply(A arg) throws SQLException;
    }

    private Connection openNew() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", user);
        props.setProperty("password", password);
        props.setProperty("connectTimeout", "5");
        props.setProperty("socketTimeout", "15");
        return DriverManager.getConnection(jdbcUrl, props);
    }

    private static boolean isHealthy(Connection conn) {
        try {
            return !conn.isClosed() && conn.isValid(2);
        } catch (SQLException ex) {
            return false;
        }
    }

    private static void closeQuietly(Connection conn) {
        try { conn.close(); } catch (SQLException ignored) {}
    }

    @Override
    public void close() {
        closed = true;
        Connection c;
        while ((c = idle.poll()) != null) {
            closeQuietly(c);
        }
        // Best-effort wait briefly for zero-leak check; pool capacity is bounded by maxConnections.
        try { TimeUnit.MILLISECONDS.sleep(10); } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
