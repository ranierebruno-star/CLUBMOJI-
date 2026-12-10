package br.com.clubmoji;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.InputStream;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.text.InputType;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.ReplacementSpan;
import android.graphics.RectF;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout pageContent, root;
    // Retain all loaded crests so adding another symbol preserves earlier inline spans.
    private final java.util.Map<String, android.graphics.drawable.Drawable> loadedCrests = new java.util.HashMap<>();
    private final java.util.Set<String> attemptedCrestLoads = new java.util.HashSet<>();
    private static final java.util.regex.Pattern CLUBMOJI_TOKEN = java.util.regex.Pattern.compile(":clubmoji:([a-z0-9_]+):|([\\uE000-\\uE003])");
    private int accent=Color.rgb(0,190,220), page=0;
    private int bg=0xff070a0f,panel=0xff11161e,panel2=0xff171d27,muted=0xff97a3b2,line=0xff27313f,accent2=0xff148fa8,heroTop=0xff103344,keyBg=0xff1d232c,keyLine=0xff303a46;
    private static final int[][] PALETTES={
        {0xff00bedc,0xff148fa8,0xff070d15,0xff111d29,0xff182737,0xffa4b7c8,0xff2a4052,0xff103344,0xff1d2a38,0xff35485b},
        {0xffe32636,0xffffffff,0xff10080c,0xff241019,0xff381923,0xffe0d0d6,0xff693344,0xff94152f,0xff2c151f,0xff79394d},
        {0xffed1c24,0xffffffff,0xff09080a,0xff1d1115,0xff32151d,0xffe0d0d3,0xff66303b,0xff95101f,0xff281219,0xff762b38},
        {0xff168b52,0xffe8d8a8,0xff07130e,0xff10251b,0xff193426,0xffb4c9ba,0xff2c5140,0xff0c3b27,0xff1a3025,0xff315744},
        {0xff20a65a,0xffffd447,0xff07170f,0xff10291b,0xff1b3b28,0xffc7d8c9,0xff31583e,0xff0c492a,0xff1c3525,0xff3b6548},
        {0xff75bde8,0xfff5f5f5,0xff071525,0xff102a43,0xff183b5a,0xffc2d9ed,0xff315574,0xff174b78,0xff1b3853,0xff3c6384},
        {0xfff2c230,0xfff4f4f4,0xff11131c,0xff242735,0xff35394a,0xffd9d5c8,0xff56505b,0xff6c571b,0xff292b38,0xff555b6d},
        {0xffb51f36,0xff174b9b,0xff090d1a,0xff1c2035,0xff30223d,0xffc8c9d7,0xff48435d,0xff5d1b3b,0xff24263a,0xff424b6a},
        {0xff62b7e8,0xffffffff,0xff071421,0xff10283b,0xff1a3b52,0xffc5d8e6,0xff34566c,0xff12608b,0xff1b3447,0xff3b6078},
        {0xffb9c4d0,0xffedf2f7,0xff0b0e13,0xff171c24,0xff222a35,0xffaeb9c7,0xff394554,0xff253243,0xff202936,0xff455466},
        {0xff1684c7,0xff111111,0xff080d13,0xff171f2a,0xff242f3c,0xffb8c6d4,0xff394d61,0xff0e4772,0xff1d2b39,0xff3b5268},
        {0xfff4f4f4,0xff171717,0xff090909,0xff1a1a1a,0xff292929,0xffc6c6c6,0xff444444,0xff3b3b3b,0xff222222,0xff555555}
    };
    private static final String[] TAB={"Início","Temas","Ferramentas","Conta"};
    private static final String[] THEME_NAMES={"Aurora","São Paulo","Flamengo","Palmeiras","Brasil","Argentina","Real Madrid","Barcelona","Manchester City","Carbono","Inter","Juventus"};
    private static final int[] THEME_COLORS={0xff00bedc,0xffe32636,0xffed1c24,0xff168b52,0xff20a65a,0xff75bde8,0xfff2c230,0xffb51f36,0xff62b7e8,0xffb9c4d0,0xff1684c7,0xfff4f4f4};
    private static final int[] THEME_IDS={1,2,3,4};

    @Override public void onCreate(Bundle state){super.onCreate(state);prefs=getSharedPreferences("clubmoji",MODE_PRIVATE);accent=prefs.getInt("accent",THEME_COLORS[0]);showPage(getIntent().getBooleanExtra("open_keyboard_settings",false)?1:0);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(prefs!=null&&intent.getBooleanExtra("open_keyboard_settings",false))showPage(1);}
    @Override protected void onResume(){super.onResume();if(prefs!=null)showPage(page);}
    private GradientDrawable shape(int color,int radius,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
    private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(radius));return d;}
    private RippleDrawable ripple(int fill,int radius,int stroke){return new RippleDrawable(ColorStateList.valueOf(0x35ffffff),shape(fill,radius,stroke),null);}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void space(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void pad(View v,int l,int t,int r,int b){v.setPadding(dp(l),dp(t),dp(r),dp(b));}
    private int mixColor(int base,int tint,float amount){
        float keep=1f-amount;
        return Color.rgb(Math.round(Color.red(base)*keep+Color.red(tint)*amount),
            Math.round(Color.green(base)*keep+Color.green(tint)*amount),
            Math.round(Color.blue(base)*keep+Color.blue(tint)*amount));
    }
    private void applyPalette(){
        int index=prefs.getInt("theme_index",1);
        boolean supported=false;
        for(int id:THEME_IDS) if(id==index) supported=true;
        if(!supported) index=1;
        if(prefs.getInt("theme_index",1)!=index) prefs.edit().putInt("theme_index",index).apply();
        int[] p=PALETTES[index];accent=p[0];accent2=p[1];
        // Superfícies recebem a cor do clube, não apenas as letras e os botões.
        bg=mixColor(0xff080d14,p[0],0.24f);
        panel=mixColor(0xff111923,p[0],0.19f);
        panel2=mixColor(0xff1a2430,p[1],0.18f);
        muted=p[5];line=mixColor(0xff273443,p[0],0.32f);
        heroTop=mixColor(0xff102b3a,p[0],0.42f);
        keyBg=mixColor(0xff202936,p[0],0.24f);
        keyLine=mixColor(0xff354354,p[1],0.28f);
        prefs.edit().putInt("accent",accent).putInt("accent_secondary",accent2).putInt("background",bg).putInt("panel_background",panel).putInt("key_background",keyBg).putInt("key_border",keyLine).apply();
    }
    private void showPage(int selected){
        page=selected; applyPalette();
        root=col();root.setBackgroundColor(bg);
        LinearLayout header=row();pad(header,20,17,20,12);
        ImageView logo=new ImageView(this);int icon=getResources().getIdentifier("clubmoji_launcher","mipmap",getPackageName());if(icon!=0)logo.setImageResource(icon);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(logo,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout brand=col();pad(brand,10,0,0,0);
        brand.addView(txt("CLUBMOJI",22,Color.WHITE,true));brand.addView(txt("SEU FUTEBOL. SUA IDENTIDADE.",9,muted,true));
        header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView status=txt("●  BETA",10,accent,true);status.setContentDescription("Informações da versão de testes");status.setBackground(shape(panel2,30,accent2));pad(status,12,8,12,8);status.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("CLUBMOJI • versão de testes").setMessage("Esta versão está em desenvolvimento. Algumas funções são básicas ou ainda estão planejadas. O catálogo de escudos e mascotes oficiais depende de licenciamento.").setPositiveButton("Entendi",null).show());header.addView(status);
        root.addView(header);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);
        pageContent=col();pad(pageContent,18,10,18,24);scroll.addView(pageContent);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        buildPage(selected);
        LinearLayout bottom=row();bottom.setBackground(shape(panel,0,accent2));pad(bottom,8,7,8,10);
        String[] icons={"⌂","✦","▦","◉"};
        for(int i=0;i<TAB.length;i++){final int ix=i;LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setBackground(ripple(i==selected?panel2:panel,14,0));item.setContentDescription(TAB[i]);TextView ic=txt(icons[i],21,i==selected?accent:muted,true);ic.setGravity(Gravity.CENTER);TextView label=txt(TAB[i],10,i==selected?Color.WHITE:muted,i==selected);label.setGravity(Gravity.CENTER);item.addView(ic);space(item,4);item.addView(label);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(56),1);lp.setMargins(dp(3),0,dp(3),0);bottom.addView(item,lp);item.setOnClickListener(v->showPage(ix));}
        root.addView(bottom);setContentView(root);
    }
    private void heading(String eyebrow,String title,String sub){TextView e=txt(eyebrow.toUpperCase(),10,accent,true);pageContent.addView(e);space(pageContent,8);pageContent.addView(txt(title,27,Color.WHITE,true));TextView d=txt(sub,13,muted,false);d.setLineSpacing(dp(3),1f);pad(d,0,7,0,18);pageContent.addView(d);}
    private LinearLayout card(){LinearLayout c=col();pad(c,16,16,16,16);c.setBackground(shape(panel,22,line));c.setElevation(dp(2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);pageContent.addView(c,lp);return c;}
    private TextView pill(String s,int color){TextView t=txt(s,9,color,true);t.setBackground(shape(panel2,30,accent2));pad(t,9,6,9,6);return t;}
    private void actionButton(LinearLayout parent,String label,Runnable action){TextView b=txt(label,12,Color.WHITE,true);b.setLetterSpacing(.06f);b.setGravity(Gravity.CENTER);pad(b,16,13,16,13);b.setBackground(gradient(accent,accent2,15));b.setElevation(dp(2));parent.addView(b,new LinearLayout.LayoutParams(-1,dp(50)));b.setOnClickListener(v->action.run());}

    private class ThemeBadgeView extends View {
        private final int themeIndex;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private Bitmap officialCrest;
        private boolean loading;
        ThemeBadgeView(Context context,int index){super(context);themeIndex=index;}
        private String crestId(){
            switch(themeIndex){
                case 1:return "spfc";
                case 2:return "flamengo";
                case 3:return "palmeiras";
                case 4:return "brasil";
                default:return null;
            }
        }
        private void loadOfficialCrest(){
            final String id=crestId();
            if(id==null||loading||officialCrest!=null)return;
            loading=true;
            new Thread(() -> {
                Bitmap loaded=null;
                try{
                    Uri uri=Uri.parse("content://br.com.clubmoji.crestprovider/"+id+".png");
                    try(InputStream in=getContentResolver().openInputStream(uri)){if(in!=null)loaded=BitmapFactory.decodeStream(in);}
                }catch(Exception ignored){}
                final Bitmap result=loaded;
                post(() -> {officialCrest=result;loading=false;invalidate();});
            }).start();
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            int w=getWidth(),h=getHeight();
            if(w<=0||h<=0)return;
            loadOfficialCrest();
            if(officialCrest!=null){
                float inset=Math.max(dp(3),Math.min(w,h)*.08f);
                canvas.drawBitmap(officialCrest,null,new RectF(inset,inset,w-inset,h-inset),paint);
                return;
            }
            // No fabricated shield: until the official file loads, show only the club ID.
            paint.setColor(Color.WHITE);paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
            paint.setTextSize(Math.max(dp(9),Math.min(w,h)*.22f));
            canvas.drawText(themeMark(themeIndex),w/2f,h/2f-(paint.ascent()+paint.descent())/2f,paint);
        }
    }

    private void buildPage(int p){if(p==0)home();else if(p==1)themes();else if(p==2)tools();else account();}
    private String themeMark(){return themeMark(Math.max(0,Math.min(THEME_NAMES.length-1,prefs.getInt("theme_index",0))));}
    private String themeMark(int i){String[] marks={"⚽","SPFC","CRF","SEP","🇧🇷","🇦🇷","RM","FCB","MC","◈","IM","J"};return marks[i];}
    private String themeDescription(int i){String[] d={"Ciano elétrico e azul profundo","Tricolor: vermelho, branco e preto","Rubro-negro: vermelho, preto e branco","Verde, branco e dourado","Verde e amarelo","Azul celeste e branco","Branco, dourado e azul-marinho","Grená, azul e dourado","Azul celeste e branco","Cinza metálico e grafite","Azul, preto e branco","Preto e branco"};return d[i];}

    private boolean enabled(){InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);for(InputMethodInfo info:imm.getEnabledInputMethodList())if(info.getPackageName().equals(getPackageName()))return true;return false;}
    private boolean selected(){String id=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);return id!=null&&id.startsWith(getPackageName()+"/");}
    private void home(){
        heading("Sua torcida começa aqui","O teclado da sua paixão.","Tudo o que você precisa para digitar com personalidade — com o futebol sempre à mão.");
        LinearLayout hero=col();pad(hero,20,22,20,20);hero.setBackground(gradient(heroTop,panel,24));
        LinearLayout heroTopRow=row();heroTopRow.addView(pill("CLUBMOJI  •  TECLADO ANDROID",0xff71e3f2),new LinearLayout.LayoutParams(0,-2,1));ThemeBadgeView watermark=new ThemeBadgeView(this,Math.max(0,Math.min(THEME_NAMES.length-1,prefs.getInt("theme_index",0))));watermark.setAlpha(.28f);heroTopRow.addView(watermark,new LinearLayout.LayoutParams(dp(78),dp(72)));hero.addView(heroTopRow);space(hero,13);
        TextView big=txt("Sua conversa.\nSua torcida.",29,Color.WHITE,true);big.setLineSpacing(dp(2),1f);hero.addView(big);
        TextView sub=txt("A identidade do futebol dentro do seu teclado.",13,0xffc4d3df,false);pad(sub,0,9,0,16);hero.addView(sub);
        TextView open=txt("PERSONALIZAR TECLADO  →",12,accent2,true);open.setLetterSpacing(.04f);pad(open,0,10,0,4);hero.addView(open);open.setOnClickListener(v->showPage(1));
        hero.setElevation(dp(3));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);hp.bottomMargin=dp(16);pageContent.addView(hero,hp);
        LinearLayout setup=card();LinearLayout top=row();top.addView(txt("Configuração do teclado",16,Color.WHITE,true),new LinearLayout.LayoutParams(0,-2,1));top.addView(pill(selected()?"ATIVO":"CONFIGURAR",selected()?0xff55d69b:0xffffc66d));setup.addView(top);space(setup,7);
        setup.addView(txt(enabled()?"CLUBMOJI está habilitado no Android.":"Ative o CLUBMOJI para ele aparecer na lista de métodos de entrada.",12,muted,false));space(setup,14);
        step(setup,"01","Ativar no Android",enabled()?"CLUBMOJI já está habilitado • tocar para gerenciar":"PENDENTE • toque para habilitar o CLUBMOJI",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        step(setup,"02","Definir como teclado",selected()?"CLUBMOJI é seu teclado atual • tocar para trocar":"PENDENTE • toque para selecionar CLUBMOJI",()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        LinearLayout test=card();test.addView(txt("EXPERIMENTE AGORA",10,accent,true));space(test,8);
        EditText field=new EditText(this);field.setTextColor(Color.WHITE);field.setHintTextColor(muted);field.setHint("Escreva e insira os emojis de clubes aqui");field.setTextSize(18);field.setMinLines(2);field.setPadding(dp(13),dp(14),dp(13),dp(14));field.setBackground(shape(keyBg,14,keyLine));test.addView(field);
        installClubmojiInputPreview(field);
        space(test,10);
        LinearLayout clubEmojiRow=row();test.addView(clubEmojiRow);
        addDemoCrestButton(clubEmojiRow,field,"SÃO PAULO","spfc",0xff21151a,0xffc90025);
        addDemoCrestButton(clubEmojiRow,field,"FLAMENGO","flamengo",0xff241116,0xffdf182d);
        space(test,7);
        LinearLayout secondClubRow=row();test.addView(secondClubRow);
        addDemoCrestButton(secondClubRow,field,"PALMEIRAS","palmeiras",0xff10251b,0xff168b52);
        addDemoCrestButton(secondClubRow,field,"BRASIL","brasil",0xff17321e,0xffffd447);
        space(test,8);test.addView(txt("Teste real do renderizador: os escudos carregados aparecem no meio da frase, alinhados ao texto e sem virar anexos. Este teste vale dentro do CLUBMOJI; outros apps precisam integrar o SDK.",11,muted,false));
        LinearLayout quick=card();quick.addView(txt("Acesso rápido",16,Color.WHITE,true));space(quick,12);LinearLayout qr=row();quick.addView(qr);
        quickAction(qr,"✦","Temas",()->showPage(1));quickAction(qr,"▦","Recursos",()->showPage(2));quickAction(qr,"◉","Proprietário",()->showPage(3));
    }
    private void addDemoCrestButton(LinearLayout parent,EditText field,String label,String club,int fill,int stroke){
        TextView button=txt(label,11,Color.WHITE,true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(ripple(fill,12,stroke));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(44),1);
        if(parent.getChildCount()>0)params.leftMargin=dp(7);
        parent.addView(button,params);
        button.setOnClickListener(v->insertClubTextGlyph(field,club));
    }
    // The preview also recognizes tokens typed or pasted with the CLUBMOJI keyboard.
    // Spans are applied in-place so the IME composing text and cursor are not reset.
    private void installClubmojiInputPreview(EditText field){
        field.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) {}
            @Override public void afterTextChanged(android.text.Editable editable){
                java.util.regex.Matcher matcher=CLUBMOJI_TOKEN.matcher(editable);
                while(matcher.find()){
                    String id=matcher.group(1);
                    if(id==null){
                        switch((int)editable.charAt(matcher.start(2))){
                            case 0xE000: id="spfc"; break;
                            case 0xE001: id="flamengo"; break;
                            case 0xE002: id="palmeiras"; break;
                            case 0xE003: id="brasil"; break;
                            default: id=null;
                        }
                    }
                    if(id==null||!("spfc".equals(id)||"flamengo".equals(id)||"palmeiras".equals(id)||"brasil".equals(id)))continue;
                    if(!loadedCrests.containsKey(id)&&attemptedCrestLoads.add(id))loadCrestForPreview(field,id);
                }
                br.com.clubmoji.sdk.ClubmojiRenderer.renderEditable(field,loadedCrests);
            }
        });
    }

    private void loadCrestForPreview(EditText field,String club){
        new Thread(() -> {
            Bitmap bitmap=null;
            try{
                Uri uri=Uri.parse("content://br.com.clubmoji.crestprovider/"+club+".png");
                try(InputStream in=getContentResolver().openInputStream(uri)){if(in!=null)bitmap=BitmapFactory.decodeStream(in);}
            }catch(Exception ignored){}
            final Bitmap loaded=bitmap;
            new Handler(Looper.getMainLooper()).post(() -> {
                if(loaded!=null){
                    loadedCrests.put(club,new android.graphics.drawable.BitmapDrawable(getResources(),loaded));
                    br.com.clubmoji.sdk.ClubmojiRenderer.renderEditable(field,loadedCrests);
                }else{
                    // Allow a later edit to retry a crest after a temporary download/provider failure.
                    attemptedCrestLoads.remove(club);
                    Toast.makeText(MainActivity.this,"Não foi possível carregar o escudo "+club+" agora. Tente novamente.",Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }

    // The shortcode remains the portable text representation; the SDK paints it inline here.
    private void insertClubTextGlyph(EditText field,String club){
        int start=Math.max(0,field.getSelectionStart());
        String token=":clubmoji:"+club+":";
        field.getText().insert(start,token);
        field.setSelection(Math.min(start+token.length(),field.length()));
    }
    private final class ClubTextGlyphSpan extends ReplacementSpan{
        private final String club; private final int size; private Bitmap bitmap;
        ClubTextGlyphSpan(String club,int size){this.club=club;this.size=size;}
        void setBitmap(Bitmap value){bitmap=value;}
        @Override public int getSize(Paint paint,CharSequence text,int start,int end,Paint.FontMetricsInt fm){
            if(fm!=null){fm.ascent=Math.min(fm.ascent,-size);fm.descent=Math.max(fm.descent,size/5);fm.top=Math.min(fm.top,fm.ascent);fm.bottom=Math.max(fm.bottom,fm.descent);}
            return size+dp(4);
        }
        @Override public void draw(Canvas canvas,CharSequence text,int start,int end,float x,int top,int y,int bottom,Paint paint){
            if(bitmap==null)return;
            int save=canvas.save();
            float h=size; canvas.translate(x,y-h*0.82f);
            Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(bitmap,null,new RectF(0,0,h,h),imagePaint);
            canvas.restoreToCount(save);
        }
    }
    private void step(LinearLayout box,String n,String title,String detail,Runnable r){LinearLayout lineRow=row();lineRow.setBackground(ripple(0xff17232d,14,0));lineRow.setMinimumHeight(dp(52));lineRow.setPadding(dp(5),dp(5),dp(5),dp(5));TextView num=txt(n,12,accent,true);num.setGravity(Gravity.CENTER);num.setBackground(shape(0xff102631,10,0));lineRow.addView(num,new LinearLayout.LayoutParams(dp(34),dp(34)));LinearLayout words=col();pad(words,11,0,0,0);words.addView(txt(title,13,Color.WHITE,true));space(words,4);words.addView(txt(detail,11,muted,false));lineRow.addView(words,new LinearLayout.LayoutParams(0,-2,1));TextView go=txt("ABRIR  ›",10,accent,true);lineRow.addView(go);lineRow.setOnClickListener(v->r.run());box.addView(lineRow);space(box,12);}
    private void quickAction(LinearLayout parent,String icon,String label,Runnable r){LinearLayout item=col();item.setGravity(Gravity.CENTER);item.setBackground(ripple(panel2,16,line));item.setMinimumHeight(dp(76));item.setPadding(dp(4),dp(9),dp(4),dp(9));TextView i=txt(icon,20,accent,true);i.setGravity(Gravity.CENTER);item.addView(i);space(item,6);TextView t=txt(label,11,Color.WHITE,true);t.setGravity(Gravity.CENTER);item.addView(t);item.setOnClickListener(v->r.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(82),1);lp.setMargins(dp(3),0,dp(3),0);parent.addView(item,lp);}
    private void themes(){
        heading("Personalização","Vista do seu jeito.","Somente temas de clubes e seleções. A identidade de cada time colore toda a interface e o teclado.");
        LinearLayout selectedCard=card();selectedCard.addView(txt("TEMAS EM DESTAQUE",10,accent,true));space(selectedCard,12);
        for(int i=0;i<THEME_IDS.length;i++){
            final int ix=THEME_IDS[i];
            boolean active=prefs.getInt("theme_index",1)==ix;
            LinearLayout r=row();
            r.setBackground(ripple(PALETTES[ix][3],15,active?PALETTES[ix][0]:PALETTES[ix][6]));
            r.setMinimumHeight(dp(76));r.setPadding(dp(10),dp(10),dp(10),dp(10));
            ThemeBadgeView crest=new ThemeBadgeView(this,ix);
            crest.setBackground(gradient(PALETTES[ix][7],PALETTES[ix][3],12));
            r.addView(crest,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout swatches=row();
            int[] colors=new int[]{PALETTES[ix][0],PALETTES[ix][1],PALETTES[ix][2]};
            for(int c:colors){View chip=new View(this);chip.setBackground(shape(c,6,0));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(8),dp(32));cp.rightMargin=dp(3);swatches.addView(chip,cp);}
            r.addView(swatches);
            LinearLayout words=col();pad(words,10,0,0,0);
            words.addView(txt(THEME_NAMES[ix],14,Color.WHITE,true));space(words,4);
            words.addView(txt(themeDescription(ix),10,PALETTES[ix][5],false));
            r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
            r.addView(txt(active?"✓ ATIVO":"APLICAR",10,PALETTES[ix][0],true));
            selectedCard.addView(r);
            r.setOnClickListener(v->{prefs.edit().putInt("theme_index",ix).apply();showPage(1);Toast.makeText(this,"Tema "+THEME_NAMES[ix]+" aplicado ao app e ao teclado.",Toast.LENGTH_SHORT).show();});
            if(i<THEME_IDS.length-1){View divider=new View(this);divider.setBackgroundColor(line);selectedCard.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));}
        }
        LinearLayout prefsCard=card();prefsCard.addView(txt("AJUSTES DE DIGITAÇÃO",10,accent,true));space(prefsCard,5);
        toggle(prefsCard,"Linha de números","Ative se quiser números fixos; desativada por padrão para liberar espaço às letras","number_row",false);
        toggle(prefsCard,"Sugestões","Exibe sugestões simples durante a digitação","suggestions",true);
        toggle(prefsCard,"Correção e acentuação automática","Corrige abreviações e acrescenta acentos comuns ao pressionar espaço","auto_correct",true);
        toggle(prefsCard,"Vibração","Resposta tátil ao pressionar as teclas","haptic",true);
        toggle(prefsCard,"Som das teclas","Som discreto ao digitar","key_sound",false);
        toggle(prefsCard,"Modo de uma mão","Preferência de layout compacto","one_hand",false);
        toggle(prefsCard,"Área de transferência","Histórico local persistente de até 50 textos, com opções de fixar, copiar e excluir","clipboard_enabled",true);
        toggle(prefsCard,"Espaço automático","Adiciona espaço após pontuação","auto_space",true);
        toggle(prefsCard,"Separar palavras automaticamente","Insere um espaço após uma breve pausa ao terminar cada palavra, sem tocar na barra de espaço","auto_word_separator",false);
        LinearLayout size=card();size.addView(txt("TAMANHO DO TECLADO",10,accent,true));space(size,5);size.addView(txt("Altura padrão mais equilibrada, teclas maiores para números e comandos e resposta mais rápida ao toque.",12,muted,false));space(size,12);
        size.addView(txt("ALTURA DO TECLADO",10,Color.WHITE,true));TextView heightValue=txt("Grande",12,accent,true);pad(heightValue,0,6,0,2);size.addView(heightValue);SeekBar seek=new SeekBar(this);seek.setMax(8);seek.setProgress(Math.max(0,Math.min(8,prefs.getInt("keyboard_height",3))));String[] heights={"Compacto","Pequeno","Médio","Confortável","Grande","Bem grande","Extra grande","Gigante","Máximo"};heightValue.setText(heights[seek.getProgress()]);seek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));seek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){heightValue.setText(heights[v]);if(user)prefs.edit().putInt("keyboard_height",v).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});size.addView(seek);LinearLayout heightPresets=row();String[] presetNames={"Padrão","Grande","Gigante"};int[] presetValues={3,5,8};for(int pi=0;pi<presetNames.length;pi++){final int value=presetValues[pi];TextView preset=txt(presetNames[pi],11,Color.WHITE,true);preset.setGravity(Gravity.CENTER);preset.setBackground(ripple(panel2,12,line));LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(0,dp(44),1);pp.setMargins(dp(3),dp(4),dp(3),0);heightPresets.addView(preset,pp);preset.setOnClickListener(v->{seek.setProgress(value);prefs.edit().putInt("keyboard_height",value).apply();heightValue.setText(heights[value]);android.widget.Toast.makeText(this,"Altura "+heights[value].toLowerCase()+" salva. Reabra o teclado para aplicar.",android.widget.Toast.LENGTH_SHORT).show();});}size.addView(heightPresets);
        space(size,12);size.addView(txt("LARGURA",10,Color.WHITE,true));TextView widthValue=txt("100% • Tela inteira",12,accent,true);pad(widthValue,0,6,0,2);size.addView(widthValue);SeekBar widthSeek=new SeekBar(this);widthSeek.setMax(8);widthSeek.setProgress(Math.max(0,Math.min(8,(prefs.getInt("keyboard_width",100)-60)/5)));widthValue.setText((60+widthSeek.getProgress()*5)+"%"+(widthSeek.getProgress()==8?" • Tela inteira":" • Lateral"));widthSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));widthSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(accent));widthSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean user){widthValue.setText((60+v*5)+"%"+(v==8?" • Tela inteira":" • Lateral"));if(user)prefs.edit().putInt("keyboard_width",60+v*5).apply();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});size.addView(widthSeek);
        space(size,12);size.addView(txt("ESTILO DAS LETRAS",10,Color.WHITE,true));space(size,5);
        String[] fontNames={"Padrão moderno","Simples","Compacta","Leve","Serifada","Monoespaçada"};
        int currentFont=Math.max(0,Math.min(5,prefs.getInt("keyboard_font",0)));
        TextView fontChoice=txt(fontNames[currentFont]+"  ▾",13,accent,true);fontChoice.setGravity(Gravity.CENTER_VERTICAL);fontChoice.setBackground(ripple(panel2,12,line));pad(fontChoice,12,13,12,13);size.addView(fontChoice,new LinearLayout.LayoutParams(-1,dp(48)));
        fontChoice.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Fonte das teclas").setSingleChoiceItems(fontNames,prefs.getInt("keyboard_font",0),(dialog,which)->{prefs.edit().putInt("keyboard_font",which).apply();fontChoice.setText(fontNames[which]+"  ▾");dialog.dismiss();Toast.makeText(this,"Fonte aplicada ao teclado ao reabri-lo.",Toast.LENGTH_SHORT).show();}).setNegativeButton("Fechar",null).show());
        TextView note=txt("Dica: use 100% para ocupar toda a tela ou reduza a largura para digitar com uma mão.",10,muted,false);pad(note,0,8,0,0);size.addView(note);
    }
    private void toggle(LinearLayout parent,String title,String detail,String key,boolean def){LinearLayout r=row();r.setBackground(ripple(0xff17232d,12,0));r.setMinimumHeight(dp(58));LinearLayout words=col();words.addView(txt(title,13,Color.WHITE,true));space(words,4);words.addView(txt(detail,10,muted,false));r.addView(words,new LinearLayout.LayoutParams(0,-2,1));Switch sw=new Switch(this);sw.setChecked(prefs.getBoolean(key,def));sw.setOnCheckedChangeListener((b,v)->prefs.edit().putBoolean(key,v).apply());r.addView(sw);r.setOnClickListener(v->sw.setChecked(!sw.isChecked()));pad(r,0,dp(10),0,dp(10));parent.addView(r);View d=new View(this);d.setBackgroundColor(line);parent.addView(d,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void tools(){
        heading("Central de ferramentas","Mais que um teclado.","Atalhos rápidos e recursos organizados para deixar tudo à mão.");
        LinearLayout live=card();LinearLayout top=row();top.addView(txt("RECURSOS DO CLUBMOJI",10,accent,true),new LinearLayout.LayoutParams(0,-2,1));top.addView(pill("VERSÃO DE TESTE",0xffffc66d));live.addView(top);space(live,10);
        tool(live,"⌨","Digitação QWERTY","Teclas, números, símbolos, acentos e comandos básicos","Disponível",0xff58d6a0,()->openKeyboardPicker("Digitação QWERTY"));
        tool(live,"⚽","Painel de futebol","Atalhos de símbolos e categorias temáticas","Básico",0xffffc66d,()->openKeyboardPicker("Painel de futebol"));
        tool(live,"▤","Área de transferência","Histórico local de textos copiados","Básico",0xffffc66d,()->openKeyboardPicker("Área de transferência"));
        tool(live,"🇧🇷","Bandeiras de seleções","Emojis Unicode de seleções com inserção direta; escudos e mascotes oficiais seguem em desenvolvimento/licenciamento","Básico",0xffffc66d,()->openKeyboardPicker("Bandeiras de seleções"));
        tool(live,"🎙","Ditado por voz","Reconhecimento de fala do Android, conforme disponibilidade do aparelho","Disponível",0xff58d6a0,()->openKeyboardPicker("Ditado por voz"));
        tool(live,"☺","Painel de emojis","Emojis organizados por categorias e inserção direta","Disponível",0xff58d6a0,()->openKeyboardPicker("Painel de emojis"));
        tool(live,"⇢","Digitação por gesto e tradução","Ainda dependem de mecanismo e integração próprios","Planejado",muted,()->showPlannedFeature("Digitação por gesto e tradução"));
        tool(live,"🌐","Idiomas","Português, inglês e espanhol com troca pelo teclado","Básico",0xffffc66d,()->openKeyboardPicker("Idiomas"));
        tool(live,"Aa","Sugestões e previsão inteligente","Sugestões locais básicas; previsão avançada ainda necessária","Básico",0xffffc66d,()->showPage(1));
        tool(live,"✦","Assistente de escrita com IA","Correção gramatical, paráfrase, mudança de tom, resumo e expansão de textos","Integração",0xffffc66d,()->showWritingAssistant());
        LinearLayout privacy=card();privacy.addView(txt("PRIVACIDADE",10,accent,true));space(privacy,8);privacy.addView(txt("Histórico de cópias e palavras aprendidas ficam armazenados somente neste aparelho.",12,muted,false));space(privacy,10);actionButton(privacy,"APAGAR DADOS LOCAIS",()->new AlertDialog.Builder(this).setTitle("Apagar dados locais?").setMessage("Isso remove o histórico da área de transferência e as palavras aprendidas neste aparelho.").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,w)->{prefs.edit().remove("clipboard_history").remove("learned_words").apply();Toast.makeText(this,"Dados locais apagados.",Toast.LENGTH_SHORT).show();}).show());
    }
    private void openKeyboardPicker(String feature){
        if(!enabled()){
            new AlertDialog.Builder(this).setTitle("Ativar o CLUBMOJI").setMessage("Para usar "+feature+", primeiro habilite o CLUBMOJI na lista de teclados do Android.").setNegativeButton("Agora não",null).setPositiveButton("Abrir configurações",(d,w)->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))).show();
            return;
        }
        Toast.makeText(this,"Selecione CLUBMOJI. No teclado, use os atalhos da barra superior para abrir "+feature+".",Toast.LENGTH_LONG).show();
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker();
    }
    private void showWritingAssistant(){
        String[] actions={"Corrigir ortografia e gramática","Parafrasear mantendo o sentido","Deixar mais formal ou profissional","Deixar mais natural e informal","Resumir texto","Expandir e desenvolver texto","Melhorar clareza e fluidez"};
        new AlertDialog.Builder(this).setTitle("Assistente de escrita com IA").setItems(actions,(dialog,which)->showPlannedFeature("Assistente de escrita com IA")).setNegativeButton("Fechar",null).show();
    }
    private void showPlannedFeature(String feature){
        new AlertDialog.Builder(this).setTitle(feature).setMessage("Este recurso ainda não está implementado nesta versão. Ele não será apresentado como funcional até estar pronto.").setPositiveButton("Entendi",null).show();
    }
    private void tool(LinearLayout parent,String icon,String title,String desc,String status,int color,Runnable action){
        LinearLayout r=row();r.setClickable(true);r.setFocusable(true);r.setBackgroundResource(android.R.drawable.list_selector_background);
        TextView ic=txt(icon,20,accent,true);ic.setGravity(Gravity.CENTER);ic.setBackground(shape(0xff202a36,12,0));r.addView(ic,new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout w=col();pad(w,11,0,6,0);w.addView(txt(title,13,Color.WHITE,true));space(w,4);w.addView(txt(desc,10,muted,false));r.addView(w,new LinearLayout.LayoutParams(0,-2,1));
        TextView s=txt(status,9,color,true);r.addView(s);TextView arrow=txt("›",20,muted,true);pad(arrow,8,0,0,0);r.addView(arrow);pad(r,0,dp(10),0,dp(10));r.setOnClickListener(v->action.run());parent.addView(r);View d=new View(this);d.setBackgroundColor(line);parent.addView(d,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private void account(){
        heading("Área do proprietário","Seu centro de controle.","Diagnóstico e manutenção local do CLUBMOJI neste aparelho.");
        LinearLayout profile=card();profile.setBackground(gradient(heroTop,panel,22));TextView emblem=txt("◉",27,0xff8ae7f3,true);emblem.setGravity(Gravity.CENTER);emblem.setBackground(shape(0xff1c3c4a,18,0));profile.addView(emblem,new LinearLayout.LayoutParams(dp(54),dp(54)));space(profile,12);profile.addView(txt("Painel do proprietário",18,Color.WHITE,true));space(profile,5);profile.addView(txt("Bloqueio local básico. Este painel não é uma conta online nem substitui autenticação segura em servidor.",12,muted,false));space(profile,15);actionButton(profile,"ENTRAR NO PAINEL  →",()->openOwnerGate());
        LinearLayout info=card();info.addView(txt("ESTADO DO APLICATIVO",10,accent,true));space(info,10);statusLine(info,"Teclado habilitado",enabled(),()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)),"Toque para abrir as configurações do Android");statusLine(info,"Teclado selecionado",selected(),()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(),"Toque para escolher o CLUBMOJI");statusLine(info,"Catálogo oficial","Aguardando licenciamento",()->new AlertDialog.Builder(this).setTitle("Catálogo oficial").setMessage("Os arquivos do São Paulo e do Flamengo são obtidos da Wikimedia Commons. A indicação de domínio público da imagem não elimina possíveis direitos de marca. Antes de distribuir ou monetizar o app, confirme as autorizações necessárias com os clubes e titulares. Os demais escudos serão incluídos após validação das fontes.").setPositiveButton("Entendi",null).show(),"Toque para saber mais");
        LinearLayout about=card();about.addView(txt("CLUBMOJI",14,Color.WHITE,true));space(about,5);about.addView(txt("Sua torcida. Sua identidade.\nVersão "+appVersionName()+" • desenvolvimento",11,muted,false));
    }
    private void statusLine(LinearLayout p,String name,boolean ok,Runnable action,String hint){LinearLayout r=row();r.setClickable(true);r.setFocusable(true);r.setBackground(ripple(panel2,12,0));LinearLayout words=col();words.addView(txt(name,12,Color.WHITE,true));space(words,4);words.addView(txt(hint,10,muted,false));r.addView(words,new LinearLayout.LayoutParams(0,-2,1));r.addView(pill(ok?"OK":"PENDENTE",ok?0xff58d6a0:0xffffc66d));TextView arrow=txt("›",20,accent,true);pad(arrow,9,0,0,0);r.addView(arrow);pad(r,10,dp(11),10,dp(11));r.setOnClickListener(v->action.run());p.addView(r);space(p,6);}
    private void statusLine(LinearLayout p,String name,String value,Runnable action,String hint){LinearLayout r=row();r.setClickable(true);r.setFocusable(true);r.setBackground(ripple(panel2,12,0));LinearLayout words=col();words.addView(txt(name,12,Color.WHITE,true));space(words,4);words.addView(txt(hint,10,muted,false));r.addView(words,new LinearLayout.LayoutParams(0,-2,1));r.addView(txt(value,10,muted,true));TextView arrow=txt("›",20,accent,true);pad(arrow,9,0,0,0);r.addView(arrow);pad(r,10,dp(11),10,dp(11));r.setOnClickListener(v->action.run());p.addView(r);space(p,6);}
    private void openOwnerGate(){boolean first=!prefs.contains("owner_pin_hash");EditText pin=new EditText(this);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setHint(first?"Crie um PIN com 6 ou mais dígitos":"Digite seu PIN");new AlertDialog.Builder(this).setTitle(first?"Criar acesso do proprietário":"Autenticação").setMessage(first?"Defina um PIN para proteger o painel neste aparelho.":"Acesso restrito ao proprietário deste aparelho.").setView(pin).setNegativeButton("Cancelar",null).setPositiveButton(first?"Criar PIN":"Entrar",(d,w)->{String v=pin.getText().toString();if(v.length()<6){toast("Use pelo menos 6 dígitos.");return;}String h=hash(v);if(first){prefs.edit().putString("owner_pin_hash",h).apply();showOwnerCommands();}else if(h.equals(prefs.getString("owner_pin_hash","")))showOwnerCommands();else toast("PIN incorreto.");}).show();}
    private String hash(String value){try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(("CLUBMOJI_OWNER_"+value).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format(java.util.Locale.US,"%02x",x));return b.toString();}catch(Exception e){return "";}}
    private String appVersionName(){
        try {
            android.content.pm.PackageInfo info=getPackageManager().getPackageInfo(getPackageName(),0);
            return info.versionName==null?"desconhecida":info.versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "desconhecida";
        }
    }
    private void showOwnerCommands(){String[] opts={"Ver diagnóstico do teclado","Apagar dados locais","Alterar PIN do proprietário"};new AlertDialog.Builder(this).setTitle("CLUBMOJI • Proprietário").setItems(opts,(dialog,which)->{if(which==0){String report="Versão: "+appVersionName()+"\nPacote: "+getPackageName()+"\nTeclado habilitado: "+(enabled()?"Sim":"Não")+"\nTeclado selecionado: "+(selected()?"Sim":"Não")+"\nCatálogo oficial: aguardando licenciamento";new AlertDialog.Builder(this).setTitle("Diagnóstico local").setMessage(report).setPositiveButton("Fechar",null).setNeutralButton("Copiar",(d,w)->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("Diagnóstico CLUBMOJI",report));toast("Diagnóstico copiado.");}).show();}else if(which==1){new AlertDialog.Builder(this).setTitle("Apagar dados locais?").setMessage("Remove histórico da área de transferência e palavras aprendidas. O PIN e os temas serão mantidos.").setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,w)->{prefs.edit().remove("clipboard_history").remove("learned_words").apply();toast("Dados locais apagados.");}).show();}else{EditText pin=new EditText(this);pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);pin.setHint("Novo PIN com 6 ou mais dígitos");new AlertDialog.Builder(this).setTitle("Alterar PIN").setView(pin).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,w)->{String value=pin.getText().toString();if(value.length()<6){toast("Use pelo menos 6 dígitos.");return;}prefs.edit().putString("owner_pin_hash",hash(value)).apply();toast("PIN atualizado neste aparelho.");}).show();}}).show();}
    public void showReceivedImage(android.graphics.drawable.Drawable image){ImageView preview=new ImageView(this);preview.setImageDrawable(image);preview.setAdjustViewBounds(true);preview.setMaxHeight(520);new AlertDialog.Builder(this).setTitle("Imagem recebida no CLUBMOJI").setView(preview).setPositiveButton("Fechar",null).show();}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
}