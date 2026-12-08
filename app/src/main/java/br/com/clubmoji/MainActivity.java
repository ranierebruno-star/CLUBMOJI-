package br.com.clubmoji;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.text.InputType;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout content, nav;
    private int accent = Color.rgb(0,190,220);
    private int page = 0;
    private EditText testField;
    private int bg = Color.rgb(8,10,14);
    private int surface = Color.rgb(19,23,30);
    private int muted = Color.rgb(160,172,186);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs=getSharedPreferences("clubmoji",MODE_PRIVATE);
        accent=prefs.getInt("accent",Color.rgb(0,190,220));
        showPage(0);
    }

    private GradientDrawable shape(int color,int radius,int strokeColor) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(radius);
        if(strokeColor!=0)d.setStroke(1,strokeColor); return d;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void gap(LinearLayout p,int h) { ViewSpace v=new ViewSpace(this); p.addView(v,new LinearLayout.LayoutParams(1,h)); }
    private void card(LinearLayout p,android.view.View child) {
        LinearLayout wrap=column(); wrap.setPadding(16,14,16,14); wrap.setBackground(shape(surface,22,Color.rgb(37,48,60)));
        wrap.addView(child); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=12; p.addView(wrap,lp);
    }
    private void showPage(int selected) {
        page=selected;
        LinearLayout root=column(); root.setBackgroundColor(bg);
        LinearLayout header=column(); header.setPadding(22,22,22,14);
        LinearLayout brand=row();
        ImageView logo=new ImageView(this); logo.setImageResource(R.mipmap.clubmoji_launcher);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER); brand.addView(logo,new LinearLayout.LayoutParams(58,58));
        LinearLayout brandText=column(); brandText.setPadding(12,0,0,0);
        brandText.addView(text("CLUBMOJI",25,Color.WHITE,true));
        brandText.addView(text("SEU TECLADO. SUA TORCIDA. SEU FUTEBOL.",10,muted,true));
        brand.addView(brandText); header.addView(brand);
        root.addView(header);
        nav=row(); nav.setPadding(12,8,12,12);
        String[] tabs={"Início","Personalizar","Recursos","Proprietário"};
        for(int i=0;i<tabs.length;i++){
            final int index=i; TextView b=text(tabs[i],12,i==selected?Color.BLACK:muted,true);
            b.setGravity(Gravity.CENTER); b.setPadding(8,13,8,13);
            b.setBackground(shape(i==selected?accent:surface,16,0));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1); lp.setMargins(3,0,3,0); nav.addView(b,lp);
            b.setOnClickListener(v->showPage(index));
        }
        root.addView(nav);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        content=column(); content.setPadding(16,4,16,24); scroll.addView(content);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(root);
        if(selected==0) home(); else if(selected==1) customize(); else if(selected==2) features(); else owner();
    }

    private void section(String title,String subtitle) {
        content.addView(text(title,21,Color.WHITE,true));
        TextView s=text(subtitle,13,muted,false); s.setPadding(0,5,0,16); content.addView(s);
    }
    private void action(String title,String detail,String button,Runnable run) {
        LinearLayout box=column(); box.addView(text(title,16,Color.WHITE,true));
        TextView d=text(detail,12,muted,false); d.setPadding(0,5,0,12); box.addView(d);
        TextView b=text(button,13,Color.BLACK,true); b.setGravity(Gravity.CENTER); b.setPadding(14,12,14,12); b.setBackground(shape(accent,14,0));
        box.addView(b); b.setOnClickListener(v->run.run()); card(content,box);
    }
    private void home() {
        section("Seu teclado de futebol","Configure, ative e teste o CLUBMOJI no seu Android.");
        LinearLayout hero=column(); hero.setPadding(18,20,18,20);
        hero.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{Color.rgb(8,47,65),Color.rgb(17,23,34),Color.rgb(10,12,18)})); ((GradientDrawable)hero.getBackground()).setCornerRadius(24);
        hero.addView(text("A TORCIDA COMEÇA AQUI",11,accent,true));
        hero.addView(text("Digite com identidade.",24,Color.WHITE,true));
        TextView desc=text("Um teclado Android com personalização e ferramentas voltadas ao universo do futebol.",13,Color.LTGRAY,false); desc.setPadding(0,8,0,14); hero.addView(desc);
        card(content,hero);
        action("01  Ativar o teclado","Abra as configurações de métodos de entrada do Android.","ABRIR CONFIGURAÇÕES",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        action("02  Selecionar CLUBMOJI","Escolha CLUBMOJI na lista de teclados disponíveis.","ESCOLHER TECLADO",()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        LinearLayout tester=column(); tester.addView(text("TESTE DE DIGITAÇÃO",15,Color.WHITE,true));
        testField=new InlineImageEditText(this); testField.setSingleLine(false); testField.setMinLines(2); testField.setTextColor(Color.WHITE); testField.setHintTextColor(muted); testField.setHint("Toque aqui e digite usando o CLUBMOJI"); testField.setPadding(12,12,12,12); testField.setBackground(shape(Color.rgb(10,14,20),14,Color.rgb(50,65,80))); tester.addView(testField);
        card(content,tester);
        content.addView(text("Dica: depois de ativar e selecionar o teclado, toque no campo acima para testar a digitação.",12,muted,false));
    }
    private void customize() {
        section("Personalização","Ajuste a aparência e o comportamento do teclado.");
        LinearLayout themes=column();
        String[][] choices={{"CLUBMOJI • Azul","#00BEDC"},{"São Paulo • Tricolor","#D21D35"},{"Flamengo • Rubro-negro","#C51C32"},{"Palmeiras • Verde","#008B50"},{"Preto • Prata","#AAB8C4"}};
        for(String[] item:choices){
            LinearLayout r=row(); TextView sw=text("●",25,Color.parseColor(item[1]),true); r.addView(sw);
            TextView name=text(item[0],14,Color.WHITE,true); name.setPadding(12,0,0,0); r.addView(name,new LinearLayout.LayoutParams(0,-2,1));
            TextView apply=text("APLICAR",11,accent,true); r.addView(apply);
            r.setPadding(8,12,8,12); themes.addView(r);
            r.setOnClickListener(v->{int color=Color.parseColor(item[1]); int background=item[0].startsWith("Palmeiras")?Color.rgb(7,23,15):item[0].startsWith("Flamengo")?Color.rgb(23,9,12):Color.rgb(9,12,17); prefs.edit().putInt("accent",color).putInt("background",background).apply(); accent=color; Toast.makeText(this,"Tema aplicado. Reabra o teclado para atualizar.",Toast.LENGTH_SHORT).show(); showPage(1);});
            View divider=new View(this); divider.setBackgroundColor(Color.rgb(43,52,62)); themes.addView(divider,new LinearLayout.LayoutParams(-1,1));
        }
        card(content,themes);
        setting("Altura do teclado","Ajuste a altura da área de digitação.", "keyboard_height",0,4,2);
        toggle("Linha de números","Exibe os números acima das letras.","number_row",true);
        toggle("Sugestões de palavras","Mostra sugestões simples durante a digitação.","suggestions",true);
        toggle("Vibração ao tocar","Resposta tátil nas teclas.","haptic",true);
        toggle("Som das teclas","Reproduz som ao tocar nas teclas.","key_sound",false);
        toggle("Modo de uma mão","Ativa a preferência de layout compacto.","one_hand",false);
        toggle("Área de transferência","Mantém histórico local de até 8 textos copiados.","clipboard_enabled",true);
        toggle("Espaço automático","Preferência de espaço após pontuação.","auto_space",true);
    }
    private void toggle(String title,String detail,String key,boolean def) {
        LinearLayout box=row(); LinearLayout labels=column(); labels.addView(text(title,14,Color.WHITE,true)); labels.addView(text(detail,11,muted,false)); box.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        Switch sw=new Switch(this); sw.setChecked(prefs.getBoolean(key,def)); sw.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean(key,v).apply()); box.addView(sw); card(content,box);
    }
    private void setting(String title,String detail,String key,int min,int max,int def) {
        LinearLayout box=column(); box.addView(text(title,14,Color.WHITE,true)); box.addView(text(detail,11,muted,false));
        SeekBar seek=new SeekBar(this); seek.setMax(max-min); seek.setProgress(prefs.getInt(key,def)-min); seek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent)); seek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u)prefs.edit().putInt(key,p+min).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        box.addView(seek); card(content,box);
    }
    private void features() {
        section("Central de recursos","O que está disponível e o que exige desenvolvimento adicional.");
        feature("Teclado QWERTY","Letras, números, símbolos, Shift, apagar, espaço e Enter.","DISPONÍVEL");
        feature("Português","Acentos por toque prolongado e correções simples locais.","BÁSICO");
        feature("Área de transferência","Histórico local com até 8 textos copiados.","BÁSICO");
        feature("Temas e personalização","Paletas de cores, altura e preferências do teclado.","BÁSICO");
        feature("Escudos oficiais e figurinhas","Catálogo de clubes, seleções, competições e mascotes depende de imagens e direitos de uso.","EM DESENVOLVIMENTO");
        feature("Deslizar para digitar, voz e tradução","Integrações adicionais necessárias; não estão implementadas nesta versão.","PENDENTE");
        feature("Sugestões inteligentes e idiomas","Motor linguístico e dicionários completos ainda necessários.","PENDENTE");
        feature("Privacidade","O histórico de cópias é armazenado localmente nas preferências do app.","INFORMAÇÃO");
    }
    private void feature(String title,String detail,String status) {
        LinearLayout box=column(); LinearLayout top=row(); top.addView(text(title,14,Color.WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView badge=text(status,9,accent,true); top.addView(badge); box.addView(top);
        TextView d=text(detail,12,muted,false); d.setPadding(0,8,0,0); box.addView(d); card(content,box);
    }
    private void owner() {
        section("Área do proprietário","Controles locais de manutenção e administração do aplicativo.");
        action("Acesso administrativo","Proteja o painel com um PIN definido neste aparelho.","ENTRAR NO PAINEL",()->openOwnerGate());
        content.addView(text("O PIN local protege somente este aparelho. Para administração remota, distribuição de catálogo e comandos exclusivos entre dispositivos, será necessário um serviço autenticado no servidor.",12,muted,false));
    }
    private void openOwnerGate() {
        boolean first=!prefs.contains("owner_pin_hash");
        EditText pin=new EditText(this); pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD); pin.setHint(first?"Crie um PIN com 6 ou mais dígitos":"Digite seu PIN");
        new AlertDialog.Builder(this).setTitle(first?"Criar acesso do proprietário":"Autenticação do proprietário").setMessage(first?"Defina seu PIN administrativo. Guarde-o com segurança.":"Acesso restrito ao proprietário deste aparelho.").setView(pin).setNegativeButton("Cancelar",null).setPositiveButton(first?"Criar PIN":"Entrar",(d,w)->{
            String value=pin.getText().toString(); if(value.length()<6){toast("Use pelo menos 6 dígitos.");return;}
            String hash=hash(value);
            if(first){prefs.edit().putString("owner_pin_hash",hash).apply();showOwnerCommands();}
            else if(hash.equals(prefs.getString("owner_pin_hash","")))showOwnerCommands(); else toast("PIN incorreto.");
        }).show();
    }
    private String hash(String value) {
        try {byte[] bytes=MessageDigest.getInstance("SHA-256").digest(("CLUBMOJI_OWNER_"+value).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(java.util.Locale.US,"%02x",x));return b.toString();}catch(Exception e){return "";}
    }
    private void showOwnerCommands() {
        String[] options={"Modo de manutenção","Funções experimentais","Registro de diagnóstico","Publicação de catálogo"};
        String[] keys={"owner_maintenance","owner_beta","owner_log","owner_catalog_publish"};
        boolean[] checked=new boolean[keys.length]; for(int i=0;i<keys.length;i++)checked[i]=prefs.getBoolean(keys[i],i==2);
        new AlertDialog.Builder(this).setTitle("CLUBMOJI • Proprietário").setMultiChoiceItems(options,checked,(d,which,isChecked)->prefs.edit().putBoolean(keys[which],isChecked).apply())
        .setPositiveButton("Concluir",null).setNeutralButton("Redefinir preferências",(d,w)->new AlertDialog.Builder(this).setMessage("Redefinir preferências sem apagar o PIN do proprietário?").setNegativeButton("Cancelar",null).setPositiveButton("Redefinir",(dd,ww)->{String hash=prefs.getString("owner_pin_hash","");prefs.edit().clear().putString("owner_pin_hash",hash).apply();accent=Color.rgb(0,190,220);showPage(1);}).show()).show();
    }

    public void showReceivedImage(android.graphics.drawable.Drawable image) {
        ImageView preview = new ImageView(this);
        preview.setImageDrawable(image);
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(520);
        new AlertDialog.Builder(this).setTitle("Imagem recebida no CLUBMOJI")
            .setView(preview).setPositiveButton("Fechar", null).show();
    }
\n    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private static class ViewSpace extends android.view.View {ViewSpace(Context c){super(c);}}
}