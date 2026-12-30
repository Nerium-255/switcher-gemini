package kr.switcher.nest;
import android.app.Activity;
import android.widget.*;
import android.os.Bundle;
import android.graphics.Color;
public class History extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        android.widget.FrameLayout frame=new android.widget.FrameLayout(this);
        Glass.setup(this,frame);int pad=Glass.dp(this,18);
        box.setPadding(pad,pad,pad,pad);frame.addView(box);
        Button close=new Button(this);Glass.style(close,2);close.setText("연결 기록 · 최근 100건     닫기");close.setOnClickListener(v->finish());box.addView(close);
        TextView log=new TextView(this);log.setTextColor(Color.WHITE);log.setTextSize(15);log.setLineSpacing(9,1);
        log.setTextIsSelectable(true);log.setText(Vault.prefs(this).getString("events","기록이 없습니다."));
        ScrollView scroll=new ScrollView(this);scroll.addView(log);scroll.setBackground(Glass.shape(this,22,0x55ccefff,0x28ffffff,0x1593adff));
        log.setPadding(pad,pad,pad,pad);log.setLineSpacing(Glass.dp(this,6),1);box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button clear=new Button(this);Glass.style(clear,3);clear.setText("기록 삭제");clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
            .setMessage("연결 기록을 지울까요?").setNegativeButton("취소",null).setPositiveButton("삭제",(a,b)->{
                Vault.prefs(this).edit().remove("events").apply();log.setText("기록이 없습니다.");
            }).show());box.addView(clear);setContentView(frame);
    }
}
