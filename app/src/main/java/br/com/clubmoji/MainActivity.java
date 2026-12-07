package br.com.clubmoji;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(32, 48, 32, 32);
        TextView title = new TextView(this);
        title.setText("CLUBMOJI\n\nTeclado de escudos de clubes de futebol. Esta primeira versao valida a ativacao do teclado e a insercao de texto de teste.");
        title.setTextSize(18);
        layout.addView(title);
        Button settings = new Button(this);
        settings.setText("Ativar teclado CLUBMOJI");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        layout.addView(settings);
        Button picker = new Button(this);
        picker.setText("Selecionar teclado");
        picker.setOnClickListener(v -> ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        layout.addView(picker);
        setContentView(layout);
    }
}
