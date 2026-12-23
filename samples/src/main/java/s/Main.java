package s;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Log;
import java.io.File;
import java.util.*;

/** Has the phone's Tamil voices say test questions into files. */
public class Main extends Activity {
    static final String[] ASK = {
        "நேரம் என்ன", "இப்போ மணி என்ன", "மணி எத்தனை ஆச்சு", "இன்று என்ன நாள்", "இன்னைக்கு என்ன தேதி", "இன்னைக்கு என்ன கிழமை",
        "திருக்குறள் சொல்லு", "ஒரு குறள் சொல்லுங்க", "இன்னொரு திருக்குறள்", "நல்ல நேரம் எப்போது", "இன்னைக்கு நல்ல நேரம் என்ன", "ராகு காலம் எப்போ",
        "எமகண்டம் எப்போது", "அடுத்த அமாவாசை எப்போ", "அமாவாசை என்றைக்கு", "பௌர்ணமி எப்போது", "தைப்பூசம் எப்போது", "பொங்கல் எப்போ வருது",
        "தீபாவளி என்றைக்கு", "இன்று என்ன நட்சத்திரம்", "இன்றைய திதி என்ன", "குளிகை நேரம் என்ன", "நாளை என்ன தேதி", "அடுத்த முகூர்த்த நாள் எப்போது",
        "ஒரு கதை சொல்லு", "வணக்கம்", "தண்ணீர் குடிச்சிட்டேன்", "அப்புறம் குடிக்கிறேன்", "கேமராவை திற", "இது என்ன மாதம்" };
    TextToSpeech t;
    final List<String[]> todo = new ArrayList<>();

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        t = new TextToSpeech(this, ok -> { Log.i("Samples", "engine " + ok); getWindow().getDecorView().postDelayed(this::begin, 3000); }, "com.google.android.tts");
    }

    void begin() {
        t.setLanguage(new Locale("ta", "IN"));
        for (Voice v : t.getVoices()) if (v.getLocale().getLanguage().equals("ta")) {
            Log.i("Samples", "voice " + v.getName() + " network " + v.isNetworkConnectionRequired() + " " + v.getFeatures());
            if (!v.getName().endsWith("language")) for (int i = 0; i < ASK.length; i++) todo.add(new String[]{v.getName(), "" + i, ASK[i]});
        }
        t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            public void onStart(String id) {}
            public void onDone(String id) { runOnUiThread(() -> next()); }
            public void onError(String id) { Log.i("Samples", "error " + id); runOnUiThread(() -> next()); }
        });
        next();
    }

    void next() {
        if (todo.isEmpty()) { Log.i("Samples", "ALL DONE"); return; }
        String[] a = todo.remove(0);
        for (Voice v : t.getVoices()) if (v.getName().equals(a[0])) t.setVoice(v);
        String name = a[0] + "_" + a[1];
        if (t.synthesizeToFile(a[2], new Bundle(), new File(getFilesDir(), name + ".wav"), name) != TextToSpeech.SUCCESS) next();
    }
}
