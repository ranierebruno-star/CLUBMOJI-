package br.com.clubmoji;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private ImageView receivedImage;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(24, 32, 24, 24);
        TextView title = new TextView(this);
        title.setText("CLUBMOJI\nTeste o teclado e a insercao de imagem demonstrativa.");
        title.setTextSize(19);
        layout.addView(title);

        Button settings = new Button(this);
        settings.setText("1. Ativar teclado CLUBMOJI");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        layout.addView(settings);

        Button picker = new Button(this);
        picker.setText("2. Selecionar teclado CLUBMOJI");
        picker.setOnClickListener(v -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        layout.addView(picker);

        TextView instruction = new TextView(this);
        instruction.setText("3. Toque no campo abaixo, escolha CLUBMOJI e use o botao Escudo de teste. A imagem recebida aparecera aqui.");
        instruction.setPadding(0, 18, 0, 8);
        layout.addView(instruction);

        EditText input = new InlineImageEditText(this);
        input.setHint("Digite aqui para testar o teclado...");
        input.setTextSize(17);
        input.setMinLines(2);
        input.setGravity(Gravity.TOP);
        input.setPadding(12, 12, 12, 12);
        layout.addView(input, new LinearLayout.LayoutParams(-1, 120));

        receivedImage = new ImageView(this);
        receivedImage.setBackgroundColor(Color.rgb(235,235,235));
        receivedImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        layout.addView(receivedImage, new LinearLayout.LayoutParams(-1, 260));

        setContentView(layout);
    }

    public void showReceivedImage(Drawable image) {
        if (receivedImage != null) receivedImage.setImageDrawable(image);
    }
}
