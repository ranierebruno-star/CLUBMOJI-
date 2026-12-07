package br.com.clubmoji;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.EditText;
import android.widget.Toast;

import androidx.core.view.inputmethod.EditorInfoCompat;
import androidx.core.view.inputmethod.InputConnectionCompat;
import androidx.core.view.inputmethod.InputContentInfoCompat;

import java.io.InputStream;

public class InlineImageEditText extends EditText {
    public InlineImageEditText(Context context) { super(context); }
    public InlineImageEditText(Context context, AttributeSet attrs) { super(context, attrs); }
    public InlineImageEditText(Context context, AttributeSet attrs, int style) { super(context, attrs, style); }

    @Override public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        InputConnection base = super.onCreateInputConnection(outAttrs);
        EditorInfoCompat.setContentMimeTypes(outAttrs, new String[]{"image/png", "image/*"});
        return InputConnectionCompat.createWrapper(base, outAttrs, (info, flags, opts) -> {
            try {
                if ((flags & InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0) {
                    info.requestPermission();
                }
                Uri uri = info.getContentUri();
                try (InputStream stream = getContext().getContentResolver().openInputStream(uri)) {
                    Drawable image = Drawable.createFromStream(stream, uri.toString());
                    if (image == null) return false;
                    ((MainActivity)getContext()).showReceivedImage(image);
                    Toast.makeText(getContext(), "Imagem recebida pelo campo de teste!", Toast.LENGTH_LONG).show();
                }
                return true;
            } catch (Exception e) {
                Toast.makeText(getContext(), "Falha ao receber imagem: " + e.getMessage(), Toast.LENGTH_LONG).show();
                return false;
            }
        });
    }
}
