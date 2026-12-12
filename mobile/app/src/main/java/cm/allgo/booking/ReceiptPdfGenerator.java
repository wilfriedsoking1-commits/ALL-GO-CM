package cm.allgo.booking;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import cm.allgo.R;

/** Génère le reçu PDF localement, sans dépendance externe. */
public final class ReceiptPdfGenerator {

    private ReceiptPdfGenerator() { }

    public static File generate(Context context, BookingRecord record) throws IOException {
        File dir = new File(context.getCacheDir(), "receipts");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Dossier de reçu indisponible");
        }
        String safeId = record.getBookingId().replaceAll("[^A-Za-z0-9_-]", "_");
        File file = new File(dir, safeId + ".pdf");

        PdfDocument document = new PdfDocument();
        try {
            PdfDocument.PageInfo pageInfo =
                    new PdfDocument.PageInfo.Builder(595, 842, 1).create();
            PdfDocument.Page page = document.startPage(pageInfo);
            Canvas canvas = page.getCanvas();

            Paint title = new Paint();
            title.setColor(Color.BLACK);
            title.setTextSize(18);
            title.setFakeBoldText(true);
            canvas.drawText(context.getString(R.string.receipt_title), 48, 70, title);

            Paint body = new Paint();
            body.setColor(Color.BLACK);
            body.setTextSize(13);

            List<String> lines = new ArrayList<>();
            lines.add(context.getString(record.isRemote()
                    ? R.string.receipt_source_server
                    : R.string.booking_notice));
            lines.add("");
            lines.add(context.getString(R.string.confirmation_ref, record.getDisplayReference()));
            lines.add(context.getString(R.string.confirmation_request_id, record.getRequestId()));
            lines.add(context.getString(R.string.detail_agency, record.getAgency()));
            lines.add(context.getString(R.string.detail_route, record.getFrom(), record.getTo()));
            lines.add(context.getString(R.string.detail_date, record.getDate()));
            lines.add(context.getString(R.string.detail_time, record.getTime()));
            lines.add(context.getString(R.string.detail_price, record.getPriceXaf()));
            lines.add(context.getString(R.string.detail_seats, record.getSeats()));

            float y = 110;
            for (String line : lines) {
                canvas.drawText(line, 48, y, body);
                y += 26;
            }

            document.finishPage(page);
            try (FileOutputStream out = new FileOutputStream(file)) {
                document.writeTo(out);
            }
        } finally {
            document.close();
        }
        return file;
    }
}
