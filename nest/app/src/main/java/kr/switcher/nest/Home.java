package kr.switcher.nest;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import android.bluetooth.BluetoothAdapter;
import org.json.JSONObject;
import java.util.*;
import static android.Manifest.permission.*;

public class Home extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final int BLUE=0xff62b0ff, WHITE=0xfff2f6ff, MUTED=0xffa7b9d3;
    LinearLayout column,root,settings,dash,nav;
    ScrollView scroll;
    TextView status,feedback,room,link,detail;
    EditText mac,key,secret,one,two;
    Switch flip,boot;
    Ble test;
    RadioButton mainTwo;
    JSONObject saved=new JSONObject();
    boolean editing;
    int dp(int n){return Glass.dp(this,n);}
    boolean compact(){return getResources().getConfiguration().screenHeightDp<715;}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
    LinearLayout stack(boolean vertical){
        LinearLayout p=new LinearLayout(this);p.setOrientation(vertical?1:0);p.setGravity(Gravity.CENTER_VERTICAL);return p;
    }
    TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;
    }
    TextView label(String s,int size,int color){
        TextView t=text(s,size,color,size>=18);t.setPadding(0,dp(9),0,dp(5));column.addView(t);return t;
    }
    ImageView icon(int id,int color,int size){
        ImageView v=new ImageView(this);v.setImageResource(id);v.setColorFilter(color);v.setLayoutParams(lp(dp(size),dp(size)));return v;
    }
    void tap(View v,String desc,Runnable action){
        v.setContentDescription(desc);v.setClickable(true);v.setFocusable(true);
        v.setForeground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x4058adff),null,Glass.shape(this,48,0,WHITE,WHITE)));
        v.setOnClickListener(x->action.run());
    }
    void history(){startActivity(new Intent(this,History.class));}
    void stop(){Recovery.stop(this,"직접 연결 중지");stopService(new Intent(this,Bridge.class));}
    void connection(){
        if(Bridge.running)new AlertDialog.Builder(this).setTitle("음성 연결 중지").setMessage("다시 연결할 때까지 자동 복구도 멈춥니다.")
            .setNegativeButton("취소",null).setPositiveButton("연결 중지",(a,b)->stop()).show();
        else if(!saved.has("one"))showSettings();else start();
    }
    void rename(){
        EditText e=new EditText(this);e.setSingleLine();e.setText(room.getText());e.setSelectAllOnFocus(true);
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(16)});
        new AlertDialog.Builder(this).setTitle("공간 이름").setView(e).setNegativeButton("취소",null)
            .setPositiveButton("저장",(a,b)->{String s=val(e);if(!s.isEmpty()){room.setText(s);getSharedPreferences("display",0).edit().putString("room",s).apply();}}).show();
    }
    void header(){
        LinearLayout top=stack(true);
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff0b1221,0xff102546,0xff104d9e}));
        top.setPadding(dp(16),0,dp(16),dp(12));root.addView(top,lp(-1,-2));
        LinearLayout bar=stack(false);top.addView(bar,lp(-1,dp(52)));
        ImageView menu=icon(R.drawable.line_list,WHITE,46);menu.setPadding(dp(12),dp(12),dp(12),dp(12));
        tap(menu,"메뉴",()->new AlertDialog.Builder(this).setTitle("스위처 홈  ·  v1.8").setItems(new String[]{"조명 제어","공간 이름 수정","연결 기록 보기","기기 설정"},(a,i)->{
            if(i==0)page(false);if(i==1)rename();if(i==2)history();if(i==3)showSettings();}).show());bar.addView(menu);
        TextView name=text("SWITCHER HOME",16,WHITE,true);name.setLetterSpacing(.09f);name.setGravity(Gravity.CENTER);bar.addView(name,weight());
        ImageView power=icon(R.drawable.line_power,WHITE,46);power.setPadding(dp(12),dp(12),dp(12),dp(12));tap(power,"음성 연결 관리",this::connection);bar.addView(power);
        LinearLayout summary=stack(false);top.addView(summary,lp(-1,-2));
        ImageView device=icon(R.drawable.line_unit,0xffbae1ff,46);device.setBackground(Glass.shape(this,30,0x366fbfff,0x49bbddff,0x2277aaff));device.setPadding(dp(10),dp(10),dp(10),dp(10));summary.addView(device);
        LinearLayout info=stack(true);info.setPadding(dp(12),0,dp(5),0);summary.addView(info,weight());
        room=text(getSharedPreferences("display",0).getString("room","내 방"),19,WHITE,true);info.addView(room);room.setOnClickListener(v->rename());
        status=text("",12,0xffc3e4ff,false);status.setPadding(0,dp(3),0,0);info.addView(status);
        TextView night=text("취침",13,WHITE,true);night.setGravity(Gravity.CENTER);
        android.graphics.drawable.Drawable moon=getDrawable(R.drawable.line_moon);moon.setBounds(0,0,dp(16),dp(16));night.setCompoundDrawables(moon,null,null,null);night.setCompoundDrawablePadding(dp(5));
        night.setPadding(dp(13),0,dp(13),0);night.setBackground(Glass.shape(this,24,0x66caeaff,0x29ffffff,0x10ffffff));
        tap(night,"취침 · 전체 끄기",()->all(false));summary.addView(night,lp(-2,dp(40)));
    }
    void light(int n){
        LinearLayout line=stack(false);line.setBackground(Glass.shape(this,54,0xff344560,0xff202e45,0xff172035));
        LinearLayout.LayoutParams pos=lp(-1,dp(compact()?70:86));pos.bottomMargin=dp(14);dash.addView(line,pos);
        for(int i=0;i<2;i++){
            boolean on=i==1;
            if(on){
                LinearLayout mid=stack(true);mid.setGravity(Gravity.CENTER);
                TextView num=text(n+"번",12,MUTED,true);mid.addView(num);
                View rule=new View(this);rule.setBackgroundColor(0xff3a4961);LinearLayout.LayoutParams q=lp(dp(1),dp(14));q.topMargin=dp(4);mid.addView(rule,q);line.addView(mid,lp(dp(32),-2));
            }
            LinearLayout half=stack(false);half.setGravity(Gravity.CENTER);
            half.addView(icon(on?R.drawable.line_sun:R.drawable.line_moon,on?0xff79bbff:0xffcedbf1,27));
            tap(half,n+"번 "+(on?"켜기":"끄기"),()->check(n,on));line.addView(half,new LinearLayout.LayoutParams(0,-1,1));
        }
    }
    void dashboard(){
        dash=stack(true);dash.setGravity(Gravity.CENTER_VERTICAL);dash.setPadding(dp(21),dp(15),dp(21),dp(15));
        light(2);light(1);
        LinearLayout pair=stack(false);dash.addView(pair,lp(-1,-2));
        for(int i=0;i<2;i++){
            boolean on=i==1;LinearLayout p=stack(false);p.setGravity(Gravity.CENTER);
            p.setBackground(on?Glass.shape(this,28,0xff419bff,0xff123e74,0xff102e5c):Glass.shape(this,28,0xff3a4861,0xff182135,0xff161e30));
            int col=on?0xff81c6ff:0xffcfdbed;
            p.addView(icon(on?R.drawable.line_sun:R.drawable.line_moon,col,16));
            String title=on?"전체 켜기":"전체 끄기";p.addView(text("  "+title,14,col,true));tap(p,title,()->all(on));
            LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,dp(48),1);x.leftMargin=on?dp(6):0;x.rightMargin=on?0:dp(6);pair.addView(p,x);
        }
        LinearLayout panel=stack(false);panel.setBackground(Glass.shape(this,14,0xff2d3a51,0xff182337,0xff151f31));panel.setPadding(dp(15),dp(13),dp(12),dp(13));
        LinearLayout.LayoutParams q=lp(-1,-2);q.topMargin=dp(15);dash.addView(panel,q);
        panel.addView(icon(R.drawable.line_link,BLUE,22));LinearLayout info=stack(true);info.setPadding(dp(13),0,dp(8),0);panel.addView(info,weight());
        link=text("",15,WHITE,true);info.addView(link);detail=text("",12,MUTED,false);detail.setPadding(0,dp(4),0,0);info.addView(detail);
        panel.addView(icon(R.drawable.line_arrow,MUTED,17));tap(panel,"Google Home 연결 관리",this::connection);
        feedback=text("",13,BLUE,false);feedback.setGravity(Gravity.CENTER);feedback.setPadding(0,dp(10),0,0);feedback.setVisibility(View.GONE);dash.addView(feedback,lp(-1,-2));
    }
    void navigation(){
        nav.removeAllViews();
        for(int i=0;i<3;i++){
            int n=i;boolean selected=n==(editing?2:0);LinearLayout p=stack(true);p.setGravity(Gravity.CENTER);
            String name=new String[]{"홈","연결 기록","설정"}[i];int col=selected?BLUE:0xffadbbd0;
            ImageView glyph=icon(new int[]{R.drawable.line_home,R.drawable.line_history,R.drawable.line_tune}[i],col,42);
            glyph.setPadding(dp(10),dp(10),dp(10),dp(10));glyph.setBackground(Glass.shape(this,24,selected?0xff348aff:0xff334157,selected?0xff173e71:0xff1d293c,selected?0xff102749:0xff172236));p.addView(glyph);
            TextView caption=text(name,12,col,selected);caption.setGravity(Gravity.CENTER);caption.setPadding(0,dp(5),0,0);p.addView(caption);
            tap(p,name,()->{if(n==1)history();else page(n==2);});nav.addView(p,weight());
        }
    }
    void showSettings(){page(true);}
    void page(boolean edit){
        editing=edit;scroll.removeAllViews();scroll.addView(edit?settings:dash,new FrameLayout.LayoutParams(-1,-2));
        scroll.scrollTo(0,0);navigation();root.requestFocus();
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(),0);
    }
    @Override public void onBackPressed(){if(editing)page(false);else super.onBackPressed();}
    EditText field(String title,String name,boolean hidden){
        label(title,14,0xffdeefff);
        EditText e=new EditText(this);e.setHint(title);e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|(hidden?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        e.setText(saved.optString(name));e.setTextSize(16);e.setSaveEnabled(false);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setMinHeight(dp(48));
        GradientDrawable bg=new GradientDrawable();e.setTextColor(Color.WHITE);e.setHintTextColor(0xffa3bfdf);bg.setColor(0xff0e1829);bg.setStroke(dp(1),0x598ccaff);bg.setCornerRadius(dp(10));
        e.setBackground(bg);column.addView(e);return e;
    }
    Button button(LinearLayout box,String s,Runnable r,boolean dark){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);
        Glass.style(b,dark?1:s.contains("지우기")?3:0);
        b.setOnClickListener(v->r.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(compact()?48:50),1);lp.setMargins(dp(2),dp(8),dp(2),dp(2));box.addView(b,lp);return b;
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(this);column.addView(r);return r;}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        try{saved=Vault.get(this);}catch(Exception e){toast("저장된 설정을 읽지 못했습니다.");}
        root=stack(true);root.setGravity(Gravity.TOP);root.setFocusableInTouchMode(true);root.requestFocus();Glass.setup(this,root);setContentView(root);
        header();scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        dashboard();
        nav=stack(false);nav.setPadding(dp(4),dp(6),dp(4),dp(14));root.addView(nav,lp(-1,-2));
        settings=stack(true);settings.setGravity(Gravity.TOP);settings.setPadding(dp(15),dp(15),dp(15),dp(26));
        column=settings;
        LinearLayout title=row();title.setGravity(Gravity.CENTER_VERTICAL);
        title.addView(text("기기 설정",19,WHITE,true),weight());TextView close=text("홈으로  ×",15,BLUE,true);
        close.setGravity(Gravity.CENTER);tap(close,"홈으로",()->page(false));title.addView(close,lp(dp(86),dp(44)));
        column=Glass.card(settings,false);
        LinearLayout space=row();space.setGravity(Gravity.CENTER_VERTICAL);space.addView(text("공간 이름",15,WHITE,false),weight());
        TextView edit=text("이름 수정",14,BLUE,true);edit.setGravity(Gravity.CENTER);space.addView(edit,lp(dp(86),dp(44)));tap(edit,"이름 수정",this::rename);
        flip=toggle("켜기와 끄기 반전",saved.optBoolean("flip"));
        boot=toggle("재부팅 후 잠금 해제 전부터 자동 연결",Vault.prefs(this).getBoolean("boot",false));
        label("자동 연결을 켜면 잠금 해제 전에도 암호화된 설정을 읽고 명령을 받습니다.",13,MUTED);
        column=Glass.card(settings,false);
        label("스위처 설정",19,Color.WHITE);
        mac=field("스위처 MAC 주소","mac",false);mac.setHint("AA:BB:CC:DD:EE:FF");
        label("Sinric Pro 연결",19,Color.WHITE);
        label("포털에서 Switch 기기를 만들고 같은 계정의 키와 기기 ID를 입력하세요. 키는 이 휴대폰에 암호화해 저장합니다.",14,MUTED);
        button(row(),"Sinric Pro 포털 열기",()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://portal.sinric.pro/"))),false);
        key=field("App Key","key",true);secret=field("App Secret","secret",true);
        label("기본 음성 명령으로 작동할 버튼",16,Color.WHITE);
        RadioGroup group=new RadioGroup(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        mainTwo=new RadioButton(this);mainTwo.setId(View.generateViewId());mainTwo.setText("2번    ");
        RadioButton mainOne=new RadioButton(this);mainOne.setId(View.generateViewId());mainOne.setText("1번");
        group.addView(mainTwo);group.addView(mainOne);column.addView(group);
        group.check(saved.optBoolean("mainTwo",true)?mainTwo.getId():mainOne.getId());
        one=field("기본 Device ID · 기존 음성 명령","one",false);
        two=field("추가 Device ID · 선택","two",false);
        TextView mapping=label("",14,0xffdeefff);
        Runnable update=()->mapping.setText(mainTwo.isChecked()?"기본 ID → 2번  /  추가 ID → 1번":"기본 ID → 1번  /  추가 ID → 2번");
        group.setOnCheckedChangeListener((g,id)->update.run());update.run();
        label("추가 ID가 없어도 두 버튼 모두 직접 조작할 수 있습니다. 설정을 바꾸면 ‘저장 후 연결’을 누르세요.",14,MUTED);
        label("연결 중에는 Google Home과 Sinric Pro를 통해 원격 명령도 받을 수 있습니다. 집을 비울 때 필요하면 연결을 중지하세요.",14,MUTED);
        LinearLayout connect=row();button(connect,"저장 후 연결",this::start,true);button(connect,"연결 중지",this::stop,false);
        column=Glass.card(settings,false);
        label("설정 백업 및 복원",19,Color.WHITE);
        label("업데이트 시 설정은 유지됩니다. 다른 휴대폰으로 옮길 때만 비밀번호로 보호된 백업이 필요합니다.",14,MUTED);
        LinearLayout files=row();
        button(files,"설정 백업",()->Transfer.pick(this,true),false);
        button(files,"설정 복원",()->Transfer.pick(this,false),false);
        button(row(),"저장 정보 지우기",()->new AlertDialog.Builder(this).setMessage("연결을 중지하고 이 앱의 키와 설정을 지울까요?")
            .setNegativeButton("취소",null).setPositiveButton("지우기",(d,w)->{Recovery.stop(this,"설정 삭제");stopService(new Intent(this,Bridge.class));Vault.clear(this);recreate();}).show(),false);
        column=settings;
        label("SWITCHER HOME  ·  v1.8",12,MUTED).setGravity(Gravity.CENTER);
        page(false);
        if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,()->{if(editing)page(false);else finish();});
    }
    Switch toggle(String title,boolean value){
        View line=new View(this);line.setBackgroundColor(0xff2b3950);column.addView(line,lp(-1,dp(1)));
        Switch sw=new Switch(this);sw.setText(title);sw.setTextSize(14);sw.setTextColor(WHITE);sw.setChecked(value);sw.setSwitchPadding(dp(10));sw.setMinHeight(dp(56));column.addView(sw,lp(-1,-2));return sw;
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(result==RESULT_OK && data!=null && data.getData()!=null && (request==41||request==42))
            Transfer.password(this,request==41,data.getData());
    }
    void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    String val(EditText e){return e.getText().toString().trim();}
    String address(){return val(mac).toUpperCase(Locale.ROOT).replace('-',':');}
    boolean ready(){
        if(test!=null){toast("전송 완료 후 시도하세요.");return false;}
        if(!BluetoothAdapter.checkBluetoothAddress(address())){showSettings();mac.setError("MAC 주소를 확인하세요");mac.requestFocus();return false;}
        if(checkSelfPermission(BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{BLUETOOTH_CONNECT,BLUETOOTH_SCAN},1);return false;
        }
        return true;
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] results){
        super.onRequestPermissionsResult(req,p,results);
        if(req==1)toast(checkSelfPermission(BLUETOOTH_CONNECT)==0?"허용됐습니다. 버튼을 다시 눌러 주세요.":"주변 기기 권한이 필요합니다.");
    }
    void check(int channel,boolean on){if(ready())send(channel,on,false);}
    void all(boolean on){if(ready())send(2,on,true);}
    void send(int channel,boolean on,boolean both){
        String title=channel+"번 "+(on?"켜기":"끄기")+" · ";
        feedback.setVisibility(View.VISIBLE);
        test=new Ble();test.progress=msg->feedback.setText(title+msg);feedback.setText(title+"연결 중…");
        test.send(this,address(),Wire.code(channel,on,flip.isChecked()),error->{
            test=null;
            if(isFinishing()||isDestroyed())return;
            if(both && channel==2 && error==null){send(1,on,true);return;}
            String summary=error==null?(both?"전체 "+(on?"켜기":"끄기")+" · 전송 완료":title+"전송 완료"):
                (both&&channel==1?"2번 전송 완료 · ":"")+title+error;
            feedback.setText(summary);
        });
    }
    void start(){
        if(!ready())return;
        if(!val(key).matches("[a-zA-Z0-9-]{32,64}")||!val(secret).matches("[!-~]{32,256}")){showSettings();toast("App Key와 App Secret을 확인하세요.");return;}
        if(!val(one).matches("[a-fA-F0-9]{24}")||(!val(two).isEmpty()&&!val(two).matches("[a-fA-F0-9]{24}"))||val(one).equalsIgnoreCase(val(two))){showSettings();toast("각 기기의 서로 다른 24자리 Device ID를 확인하세요.");return;}
        try{
            if(!saved.has("client"))saved.put("client",String.format(Locale.ROOT,"02:%02X:%02X:%02X:%02X:%02X",rand(),rand(),rand(),rand(),rand()));
            saved.put("mainTwo",mainTwo.isChecked()).put("mac",address()).put("flip",flip.isChecked()).put("key",val(key)).put("secret",val(secret))
                .put("one",val(one).toLowerCase(Locale.ROOT)).put("two",val(two).toLowerCase(Locale.ROOT));
            Vault.save(this,saved,boot.isChecked());
            Recovery.enable(this,boot.isChecked());page(false);
            startForegroundService(new Intent(this,Bridge.class).setAction("manual"));
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(POST_NOTIFICATIONS)!=0)requestPermissions(new String[]{POST_NOTIFICATIONS},2);
            toast("연결 시작 · 상단에서 상태를 확인하세요.");
        }catch(Exception e){toast("설정 저장 또는 연결 시작 실패");}
    }
    int rand(){return new java.security.SecureRandom().nextInt(256);}
    public void onSharedPreferenceChanged(SharedPreferences p,String k){
        boolean run=Bridge.running;
        status.setText(run?p.getString("status","연결 준비 중"):"음성 연결 중지됨");
        link.setText(!saved.has("one")?"Google Home 연결 설정":run?"Google Home 연결 관리":"Google Home 다시 연결");
        detail.setText(!saved.has("one")?"스위처와 음성 제어 설정":(saved.optBoolean("mainTwo",true)?"2번":"1번")+" 기본 음성  ·  "+(p.getBoolean("boot",false)?"자동 연결 켜짐":"자동 연결 꺼짐"));
    }
    @Override protected void onResume(){super.onResume();Recovery.resume(this,"앱 열기 · 복구 요청");Vault.prefs(this).registerOnSharedPreferenceChangeListener(this);onSharedPreferenceChanged(Vault.prefs(this),"");}
    @Override protected void onPause(){Vault.prefs(this).unregisterOnSharedPreferenceChangeListener(this);super.onPause();}
    @Override protected void onDestroy(){if(test!=null)test.finish("취소");super.onDestroy();}
}
