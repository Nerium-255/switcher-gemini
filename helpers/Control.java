package kr.switcher.remote;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

public class Control extends Activity {
    private static final String TARGET = "com.example.switcher_local.voice";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null || !Intent.ACTION_MAIN.equals(getIntent().getAction())
                || (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            finish();
            return;
        }
        if (getPackageName().endsWith(".listen")) return;
        send(1, getPackageName().endsWith(".on"));
    }
    protected void send(int number, boolean on) {
        Intent command = new Intent("WIDGET_ACTION")
            .setClassName(TARGET, "com.example.switcher_local.MainActivity")
            .putExtra("switch", Integer.toString(number))
            .putExtra("action", on ? "on" : "off")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(command);
        } catch (RuntimeException e) {
            Toast.makeText(this,"스위처 로컬 음성판을 먼저 설치하고 기기를 등록하세요.",Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
