package br.com.clubmoji;

import android.inputmethodservice.InputMethodService;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

public class ClubmojiImeService extends InputMethodService {
    @Override public View onCreateInputView() {
        LinearLayout layout = new LinearLayout(this);
        layout.setPadding(8, 8, 8, 8);
        Button test = new Button(this);
        test.setText("CLUBMOJI ⚽ Inserir teste");
        test.setOnClickListener(v -> {
            if (getCurrentInputConnection() != null) getCurrentInputConnection().commitText(" [CLUBMOJI] ", 1);
        });
        layout.addView(test);
        return layout;
    }
}
