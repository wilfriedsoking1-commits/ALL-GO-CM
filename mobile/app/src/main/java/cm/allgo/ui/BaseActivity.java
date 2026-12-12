package cm.allgo.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import cm.allgo.R;

/**
 * Activité de base commune : centre le contenu et le limite à
 * {@code content_max_width} sur les écrans larges, sans toucher aux layouts
 * ni aux identifiants de vues existants.
 */
public abstract class BaseActivity extends AppCompatActivity {

    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        install(LayoutInflater.from(this).inflate(layoutResID, null));
    }

    @Override
    public void setContentView(View view) {
        install(view);
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        MaxWidthFrameLayout wrapper = wrap(view);
        super.setContentView(wrapper, params);
        center(wrapper);
    }

    /** Enveloppe une vue dans le conteneur à largeur maximale, puis l'affiche. */
    private void install(View content) {
        MaxWidthFrameLayout wrapper = wrap(content);
        super.setContentView(wrapper);
        center(wrapper);
    }

    private MaxWidthFrameLayout wrap(View content) {
        MaxWidthFrameLayout wrapper = new MaxWidthFrameLayout(this);
        wrapper.setMaxWidth((int) getResources().getDimension(R.dimen.content_max_width));
        wrapper.setBackgroundColor(ContextCompat.getColor(this, R.color.color_surface));
        wrapper.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return wrapper;
    }

    /** Centre la colonne horizontalement sur les écrans plus larges que la limite. */
    private void center(View wrapper) {
        ViewGroup.LayoutParams lp = wrapper.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams frameParams = (FrameLayout.LayoutParams) lp;
            frameParams.gravity = Gravity.CENTER_HORIZONTAL;
            wrapper.setLayoutParams(frameParams);
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Fond blanc identique aux écrans pour les marges latérales des grandes tablettes.
        getWindow().setBackgroundDrawableResource(R.color.color_surface);
    }
}
