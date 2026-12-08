package br.com.clubmoji;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.CheckBox;
import android.widget.SeekBar;
import android.app.AlertDialog;
import android.text.InputType;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import android.widget.ScrollView;

public class MainActivity extends Activity {
    private ImageView receivedImage;
    private SharedPreferences prefs;
    private int selectedAccent = Color.rgb(0,170,220);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("clubmoji", MODE_PRIVATE);
        selectedAccent = prefs.getInt("accent", Color.rgb(0,170,220));
        buildScreen();
    }

    private void buildScreen() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(22, 20, 22, 24);
        page.setBackgroundColor(Color.rgb(8,8,10));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.clubmoji_launcher);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        page.addView(logo, new LinearLayout.LayoutParams(132,132));

        TextView title = new TextView(this);
        title.setText("CLUBMOJI");
        title.setTextColor(Color.WHITE); title.setTextSize(25);
        title.setGravity(Gravity.CENTER); title.setPadding(0,6,0,2);
        page.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Seu teclado. Sua torcida. Seu futebol.");
        sub.setTextColor(Color.LTGRAY); sub.setGravity(Gravity.CENTER);
        sub.setPadding(0,0,0,14); page.addView(sub);

        Button activate = new Button(this);
        activate.setText("1. Ativar teclado CLUBMOJI");
        activate.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        page.addView(activate, new LinearLayout.LayoutParams(-1,52));

        Button choose = new Button(this);
        choose.setText("2. Selecionar CLUBMOJI como teclado");
        choose.setOnClickListener(v -> ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        page.addView(choose, new LinearLayout.LayoutParams(-1,52));

        TextView themeTitle = new TextView(this);
        themeTitle.setText("PERSONALIZE AS CORES DO TECLADO");
        themeTitle.setTextColor(Color.WHITE); themeTitle.setTextSize(14);
        themeTitle.setPadding(0,18,0,8); page.addView(themeTitle);

        addTheme(page, "Azul CLUBMOJI", Color.rgb(0,170,220), Color.rgb(10,10,12));
        addTheme(page, "São Paulo • vermelho", Color.rgb(210,25,45), Color.rgb(12,12,14));
        addTheme(page, "Flamengo • vermelho", Color.rgb(205,20,35), Color.rgb(20,10,10));
        addTheme(page, "Palmeiras • verde", Color.rgb(0,145,75), Color.rgb(7,18,12));
        addTheme(page, "Preto e prata", Color.rgb(180,190,200), Color.rgb(8,8,10));

        TextView feedbackTitle = new TextView(this);
        feedbackTitle.setText("FEEDBACK DO TECLADO");
        feedbackTitle.setTextColor(Color.WHITE); feedbackTitle.setTextSize(14);
        feedbackTitle.setPadding(0,14,0,6); page.addView(feedbackTitle);
        addToggle(page, "haptic", "Vibração nas teclas", true);
        addToggle(page, "key_sound", "Som ao tocar nas teclas", false);
        addToggle(page, "suggestions", "Sugestões de palavras", true);
        addToggle(page, "auto_space", "Espaço automático após pontuação", true);
        addToggle(page, "one_hand", "Modo de uma mão", false);
        addToggle(page, "number_row", "Linha de números", true);
        addToggle(page, "clipboard_enabled", "Histórico da área de transferência", true);

        TextView sizeTitle = new TextView(this);
        sizeTitle.setText("ALTURA DO TECLADO");
        sizeTitle.setTextColor(Color.WHITE); sizeTitle.setTextSize(14);
        sizeTitle.setPadding(0,14,0,4); page.addView(sizeTitle);
        SeekBar height = new SeekBar(this);
        height.setMax(4); height.setProgress(prefs.getInt("keyboard_height",2));
        height.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s,int p,boolean u) { if(u) prefs.edit().putInt("keyboard_height",p).apply(); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        page.addView(height, new LinearLayout.LayoutParams(-1,42));

        Button admin = new Button(this);
        admin.setText("PAINEL EXCLUSIVO DO PROPRIETÁRIO");
        admin.setAllCaps(false);
        admin.setOnClickListener(v -> openOwnerGate());
        LinearLayout.LayoutParams adminLp = new LinearLayout.LayoutParams(-1,54);
        adminLp.topMargin=20; page.addView(admin,adminLp);

        TextView tools = new TextView(this);
        tools.setText("O teclado já inclui digitação básica e um painel de transferência para colar o último texto copiado. O catálogo de escudos, figurinhas e recursos inteligentes será desenvolvido nas próximas etapas.");
        tools.setTextColor(Color.LTGRAY); tools.setTextSize(13);
        tools.setPadding(0,16,0,8); page.addView(tools);

        EditText test = new EditText(this);
        test.setHint("Campo para testar a digitação...");
        test.setTextColor(Color.WHITE); test.setHintTextColor(Color.GRAY);
        page.addView(test, new LinearLayout.LayoutParams(-1,54));

        receivedImage = new ImageView(this);
        receivedImage.setAdjustViewBounds(true);
        page.addView(receivedImage, new LinearLayout.LayoutParams(-1,120));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    public void showReceivedImage(android.graphics.drawable.Drawable image) {
        if (receivedImage != null) receivedImage.setImageDrawable(image);
    }

    private void openOwnerGate() {
        boolean first = !prefs.contains("owner_pin_hash");
        EditText pin = new EditText(this);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setHint(first ? "Crie um PIN de 6 dígitos" : "Digite seu PIN de administrador");
        new AlertDialog.Builder(this).setTitle(first ? "Configurar proprietário" : "Acesso do proprietário")
            .setMessage(first ? "Crie um PIN privado para proteger os comandos administrativos neste aparelho." : "Somente quem conhece o PIN pode abrir os comandos administrativos.")
            .setView(pin).setNegativeButton("Cancelar",null).setPositiveButton(first ? "Criar PIN" : "Entrar",(d,w)->{
                String value=pin.getText().toString();
                if(value.length()<6) { toast("O PIN precisa ter pelo menos 6 números."); return; }
                String hash=hashPin(value);
                if(first) { prefs.edit().putString("owner_pin_hash",hash).apply(); showOwnerPanel(); }
                else if(hash.equals(prefs.getString("owner_pin_hash",""))) showOwnerPanel();
                else toast("PIN incorreto.");
            }).show();
    }

    private String hashPin(String value) {
        try {
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(("CLUBMOJI_OWNER_"+value).getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder();
            for(byte b:bytes) out.append(String.format(java.util.Locale.US,"%02x",b));
            return out.toString();
        } catch(Exception e) { return ""; }
    }

    private void showOwnerPanel() {
        LinearLayout panel=new LinearLayout(this); panel.setPadding(24,12,24,12); panel.setOrientation(LinearLayout.VERTICAL);
        TextView info=new TextView(this);
        info.setText("CONTROLES DO PROPRIETÁRIO\\nAcesso local protegido por PIN neste aparelho.");
        panel.addView(info);
        addToggle(panel,"owner_maintenance","Modo de manutenção",false);
        addToggle(panel,"owner_beta","Receber funções experimentais",false);
        addToggle(panel,"owner_log","Registro de diagnóstico",true);
        addToggle(panel,"owner_catalog_publish","Permitir publicação do catálogo",false);
        new AlertDialog.Builder(this).setTitle("CLUBMOJI • Administração").setView(panel)
            .setPositiveButton("Salvar",null)
            .setNeutralButton("Redefinir preferências",(d,w)->new AlertDialog.Builder(this)
                .setMessage("Redefinir temas e preferências? O PIN do proprietário será preservado.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Redefinir",(dd,ww)->{
                    String pinHash=prefs.getString("owner_pin_hash","");
                    prefs.edit().clear().putString("owner_pin_hash",pinHash).apply();
                    selectedAccent=Color.rgb(0,170,220); buildScreen(); toast("Preferências redefinidas.");
                }).show()).show();
    }

    private void toast(String message) {
        android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
    }

    private void addToggle(LinearLayout page, String key, String label, boolean defaultValue) {
        Button b = new Button(this);
        boolean enabled = prefs.getBoolean(key, defaultValue);
        b.setText(label + ": " + (enabled ? "ativado" : "desativado"));
        b.setAllCaps(false);
        b.setOnClickListener(v -> {
            boolean next = !prefs.getBoolean(key, defaultValue);
            prefs.edit().putBoolean(key, next).apply();
            b.setText(label + ": " + (next ? "ativado" : "desativado"));
        });
        page.addView(b, new LinearLayout.LayoutParams(-1, 46));
    }

    private void addTheme(LinearLayout page, String label, int accent, int background) {
        Button b = new Button(this);
        b.setText(label); b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));
        b.setOnClickListener(v -> {
            prefs.edit().putInt("accent", accent).putInt("background", background).apply();
            selectedAccent = accent;
            android.widget.Toast.makeText(this, "Tema aplicado. Abra novamente o teclado CLUBMOJI.", android.widget.Toast.LENGTH_SHORT).show();
        });
        page.addView(b, new LinearLayout.LayoutParams(-1,46));
    }
}