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
import cm.allgo.model.BookingReceipt;
import cm.allgo.network.BookingMapper;

/** Génère le « Reçu de réservation » PDF depuis le reçu du serveur (M1-S5). */
public final class ReceiptPdfGenerator {

    private ReceiptPdfGenerator() { }

    public static File generate(Context context, BookingReceipt receipt) throws IOException {
        File dir = new File(context.getCacheDir(), "receipts");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Dossier de reçu indisponible");
        }
        String safeId = receipt.getReference().replaceAll("[^A-Za-z0-9_-]", "_");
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

            String[] parts = BookingMapper.splitDepartureAt(receipt.getDepartureAt());
            List<String> lines = new ArrayList<>();
            lines.add(context.getString(R.string.receipt_source_server));
            lines.add(context.getString(R.string.receipt_not_unpaid));
            lines.add("");
            lines.add(context.getString(R.string.confirmation_ref, receipt.getReference()));
            lines.add(context.getString(R.string.receipt_passenger, receipt.getPassengerDisplayName()));
            lines.add(context.getString(R.string.detail_agency, receipt.getAgencyName()));
            lines.add(context.getString(R.string.receipt_operator, receipt.getOperator()));
            lines.add(context.getString(R.string.detail_route,
                    receipt.getOrigin(), receipt.getDestination()));
            if (!parts[0].isEmpty()) {
                lines.add(context.getString(R.string.detail_date, parts[0]));
            }
            if (!parts[1].isEmpty()) {
                lines.add(context.getString(R.string.detail_time, parts[1]));
            }
            lines.add(context.getString(R.string.receipt_category, receipt.getCategory()));
            lines.add(context.getString(R.string.detail_price, receipt.getPriceXaf()));
            lines.add(context.getString(R.string.receipt_status, receipt.getStatus()));
            lines.add(context.getString(R.string.receipt_payment_state, receipt.getPaymentState()));
            lines.add(context.getString(R.string.receipt_issued_at, receipt.getIssuedAt()));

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
