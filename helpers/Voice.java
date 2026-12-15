package kr.switcher.remote;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.speech.*;
import android.widget.*;
import android.view.Gravity;
import android.Manifest;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.regex.*;

public class Voice extends Control implements RecognitionListener {
    private TextView status;
    private Button retry, system;
    private SpeechRecognizer engine;
    private final Handler timer = new Handler(android.os.Looper.getMainLooper());
    private final Runnable timeout = () -> stop("시간이 초과됐습니다. 다시 시도하세요.");
    private boolean active;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (isFinishing()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        int gap = (int)(20 * getResources().getDisplayMetrics().density);
        box.setPadding(gap,gap,gap,gap);
        status = new TextView(this);
        status.setTextSize(21);
        status.setGravity(Gravity.CENTER);
        status.setText("마이크 준비 중…");
        box.addView(status);
        TextView hint = new TextView(this);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0,gap,0,gap);
        hint.setText("“불 켜 줘”  ·  “2번 불 꺼 줘”\n번호를 생략하면 1번으로 보냅니다.");
        box.addView(hint);
        retry = new Button(this);
        retry.setText("다시 듣기");
        retry.setOnClickListener(v -> begin());
        box.addView(retry);
        system = new Button(this);
        system.setText("기본 음성 입력 사용");
        system.setOnClickListener(v -> {
            try { startActivityForResult(speech(), 62); }
            catch (RuntimeException e) { stop("기본 음성 입력을 사용할 수 없습니다."); }
        });
        box.addView(system);
        Button cancel = new Button(this);
        cancel.setText("취소");
        cancel.setOnClickListener(v -> finish());
        box.addView(cancel);
        setContentView(box);
        retry.setEnabled(false);
        system.setEnabled(false);
        timer.postDelayed(this::begin, 600);
    }
    private Intent speech() {
        return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ko-KR")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
    }
    private void begin() {
        if (isFinishing() || active) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 41);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stop("음성 인식 서비스가 없습니다. 기본 음성 입력을 눌러 보세요.");
            return;
        }
        try {
            retry.setEnabled(false);
            system.setEnabled(false);
            active = true;
            status.setText("마이크 연결 중…");
            engine = SpeechRecognizer.createSpeechRecognizer(this);
            engine.setRecognitionListener(this);
            timer.postDelayed(timeout,15000);
            engine.startListening(speech());
        } catch (RuntimeException e) { stop("마이크를 열 수 없습니다. 기본 음성 입력을 이용하세요."); }
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if (request != 41) return;
        if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) timer.postDelayed(this::begin,350);
        else stop("앱 정보 → 권한에서 마이크를 허용해 주세요.");
    }
    private void stop(String message) {
        active = false;
        timer.removeCallbacksAndMessages(null);
        if (engine != null) { engine.destroy(); engine = null; }
        if (status != null) {
            status.setText(message);
            retry.setEnabled(true);
            system.setEnabled(true);
        }
    }
    @Override public void onReadyForSpeech(Bundle b) { if(active) status.setText("지금 말씀하세요"); }
    @Override public void onBeginningOfSpeech() { if(active) status.setText("듣고 있습니다…"); }
    @Override public void onEndOfSpeech() { if(active) status.setText("확인 중…"); }
    @Override public void onError(int code) {
        if (!active) return;
        String msg;
        switch (code) {
            case 1: case 2: msg = "네트워크 연결을 확인하세요."; break;
            case 6: case 7: msg = "잘 듣지 못했습니다. 다시 말씀해 주세요."; break;
            case 8: case 3: msg = "마이크가 사용 중일 수 있습니다. 잠시 뒤 다시 시도하세요."; break;
            case 9: msg = "마이크 권한을 확인하세요."; break;
            default: msg = "기본 음성 입력을 시도해 주세요.";
        }
        stop(msg + " (" + code + ")");
    }
    @Override public void onResults(Bundle b) {
        if (active) handle(b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION));
    }
    @Override protected void onActivityResult(int req,int result,Intent data) {
        super.onActivityResult(req,result,data);
        if (req == 62) handle(result == RESULT_OK && data != null ?
            data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null);
    }
    private void handle(ArrayList<String> words) {
        if (isFinishing()) return;
        stop("명령을 인식하지 못했습니다.");
        if (words == null || words.isEmpty()) return;
        String value = words.get(0);
        int command = Command.parse(value);
        if (command == 0) { status.setText("다시 말씀해 주세요\n“" + value + "”"); return; }
        send(Math.abs(command),command > 0);
    }
    @Override public void onPartialResults(Bundle b) {}
    @Override public void onRmsChanged(float f) {}
    @Override public void onBufferReceived(byte[] data) {}
    @Override public void onEvent(int n,Bundle b) {}
    @Override protected void onStop() { stop("음성 입력 중단됨"); super.onStop(); }
    @Override protected void onDestroy() { stop(""); super.onDestroy(); }
}
