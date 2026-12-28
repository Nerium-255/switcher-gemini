package kr.switcher.nest;
import android.app.Activity;
import android.widget.*;
import android.os.Bundle;
import android.graphics.Color;
public class History extends Activity {
    public void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.WHITE);
        box.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets b=i.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(32,b.top+16,32,b.bottom+16);return i;
        });
        Button close=new Button(this);close.setText("연결 기록 · 최근 100건     닫기");close.setOnClickListener(v->finish());box.addView(close);
        TextView log=new TextView(this);log.setTextColor(0xff163e38);log.setTextSize(15);log.setLineSpacing(9,1);
        log.setTextIsSelectable(true);log.setText(Vault.prefs(this).getString("events","기록이 없습니다."));
        ScrollView scroll=new ScrollView(this);scroll.addView(log);box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button clear=new Button(this);clear.setText("기록 삭제");clear.setOnClickListener(v->new android.app.AlertDialog.Builder(this)
            .setMessage("연결 기록을 지울까요?").setNegativeButton("취소",null).setPositiveButton("삭제",(a,b)->{
                Vault.prefs(this).edit().remove("events").apply();log.setText("기록이 없습니다.");
            }).show());box.addView(clear);setContentView(box);
    }
}
