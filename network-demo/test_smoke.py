"""Black-box test of actual Java server; no external dependencies."""
import socket, time, uuid
with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
    s.settimeout(0.2)
    token = str(uuid.uuid4())
    deadline = time.monotonic() + 5
    while True:
        s.sendto(("PING " + token).encode(), ("127.0.0.1", 50000))
        try:
            response, _ = s.recvfrom(1201)
            assert response == ("PONG " + token).encode(), response
            break
        except socket.timeout:
            if time.monotonic() >= deadline:
                raise AssertionError("No PONG within startup deadline")
    for bad in [b"INVALID", b"PING not-a-uuid", b"x" * 1201]:
        s.sendto(bad, ("127.0.0.1", 50000))
        try:
            s.recvfrom(1201)
            raise AssertionError("Unexpected response to invalid datagram")
        except socket.timeout:
            pass
    s.sendto(("PING " + token).encode(), ("127.0.0.1", 50000))
    assert s.recvfrom(1201)[0] == ("PONG " + token).encode()
print("PASS: correlated PONG, invalid and oversized packets ignored, server remains available")
