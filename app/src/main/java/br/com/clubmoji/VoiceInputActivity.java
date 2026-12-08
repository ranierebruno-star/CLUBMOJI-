package br.com.clubmoji;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.widget.Toast;
import java.util.ArrayList;

public class VoiceInputActivity extends Activity {
    private static final int REQUEST_SPEECH = 7401;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String language = getSharedPreferences("clubmoji", MODE_PRIVATE).getString("keyboard_language", "pt-BR");
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
        speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language);
        speech.putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale para digitar no CLUBMOJI");
        try { startActivityForResult(speech, REQUEST_SPEECH); }
        catch (Exception e) { Toast.makeText(this, "Nenhum serviço de reconhecimento de voz está disponível.", Toast.LENGTH_LONG).show(); finish(); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                Intent result = new Intent("br.com.clubmoji.VOICE_TEXT");
                result.setPackage(getPackageName());
                result.putExtra("text", results.get(0));
                sendBroadcast(result);
            }
        }
        finish();
    }
}
