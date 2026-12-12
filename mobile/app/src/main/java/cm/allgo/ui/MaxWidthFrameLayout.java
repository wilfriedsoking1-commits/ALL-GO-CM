package cm.allgo.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/**
 * Conteneur qui limite la largeur du contenu sur les grands écrans (tablettes,
 * paysage) afin de garder une colonne lisible. Sur téléphone, il se comporte
 * comme un FrameLayout classique.
 */
public class MaxWidthFrameLayout extends FrameLayout {

    private int maxWidthPx = Integer.MAX_VALUE;

    public MaxWidthFrameLayout(Context context) {
        super(context);
    }

    public MaxWidthFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public MaxWidthFrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    /** Largeur maximale en pixels ; une valeur <= 0 désactive la limite. */
    public void setMaxWidth(int px) {
        if (px > 0 && px != maxWidthPx) {
            maxWidthPx = px;
            requestLayout();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
                && width > maxWidthPx) {
            widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, MeasureSpec.EXACTLY);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}
