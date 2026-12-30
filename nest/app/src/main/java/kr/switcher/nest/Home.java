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
    LinearLayout column;
    TextView status,feedback;
    EditText mac,key,secret,one,two;
    CheckBox flip,boot;
    Ble test;
    RadioButton mainTwo;
    JSONObject saved=new JSONObject();
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(9),0,dp(5));column.addView(t);return t;
    }
    EditText field(String title,String name,boolean hidden){
        label(title,14,0xff25433c);
        EditText e=new EditText(this);e.setHint(title);e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT|(hidden?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        e.setText(saved.optString(name));e.setTextSize(16);e.setSaveEnabled(false);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setMinHeight(dp(48));
        GradientDrawable bg=new GradientDrawable();bg.setColor(Color.WHITE);bg.setStroke(dp(1),0xffb4c9c3);bg.setCornerRadius(dp(10));
        e.setBackground(bg);column.addView(e);return e;
    }
    void button(LinearLayout box,String s,Runnable r,boolean dark){
        Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(15);
        b.setTextColor(dark?Color.WHITE:0xff00594e);
        GradientDrawable bg=new GradientDrawable();bg.setColor(dark?0xff006859:0xffdceee9);bg.setCornerRadius(dp(12));b.setBackground(bg);
        b.setOnClickListener(v->r.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(50),1);lp.setMargins(dp(2),dp(8),dp(2),dp(2));box.addView(b,lp);
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(this);column.addView(r);return r;}
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);

        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(0xfff5f9f8);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime()|WindowInsets.Type.displayCutout());
            v.setPadding(in.left,in.top,in.right,in.bottom);return i;});
        column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setPadding(dp(20),dp(14),dp(20),dp(40));
        scroll.addView(column);setContentView(scroll);
        scroll.post(() -> {
            WindowInsetsController bars=scroll.getWindowInsetsController();
            if(bars!=null) bars.setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        });
        try{saved=Vault.get(this);}catch(Exception e){toast("저장한 키를 읽지 못했습니다. 다시 입력하세요.");}
        label("스위처 홈",28,0xff13352e).setTypeface(Typeface.DEFAULT_BOLD);
        label("Google Home  ·  v1.6",14,0xff526961);
        status=label("",17,0xff006859);
        LinearLayout controls=row();button(controls,"저장 후 연결",this::start,true);button(controls,"연결 중지",()->{Recovery.stop(this,"직접 연결 중지");stopService(new Intent(this,Bridge.class));},false);
        label("01   스위치 직접 제어",19,0xff13352e);
        label("스위처의 MAC 주소를 입력하세요. 음성 연결 중에도 버튼으로 제어할 수 있습니다.",14,0xff526961);
        mac=field("스위처 MAC 주소","mac",false);mac.setHint("AA:BB:CC:DD:EE:FF");
        flip=new CheckBox(this);flip.setText("켜기와 끄기 반전");flip.setChecked(saved.optBoolean("flip"));column.addView(flip);
        LinearLayout primary=row();
        button(primary,"2번 켜기",()->check(2,true),true);
        button(primary,"2번 끄기",()->check(2,false),true);
        LinearLayout other=row();
        button(other,"1번 켜기",()->check(1,true),false);
        button(other,"1번 끄기",()->check(1,false),false);
        feedback=label("명령 대기 중",14,0xff006859);
        button(row(),"연결 기록 보기 · 캡처 가능",()->startActivity(new Intent(this,History.class)),false);
        boot=new CheckBox(this);boot.setText("재부팅 후 잠금 해제 전부터 자동 연결");boot.setChecked(Vault.prefs(this).getBoolean("boot",false));column.addView(boot);
        label("선택하면 잠금 해제 전에도 앱이 암호화된 연결 정보를 읽어 명령을 받습니다. 저장 후 연결을 눌러 적용하세요. 직접 중지하면 복구도 멈춥니다.",14,0xff526961);
        label("02   Sinric Pro 연결",19,0xff13352e);
        label("포털에서 Switch 기기를 만들고 같은 계정의 키와 기기 ID를 입력하세요. 키는 이 휴대폰에 암호화해 저장합니다.",14,0xff526961);
        button(row(),"Sinric Pro 포털 열기",()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://portal.sinric.pro/"))),false);
        key=field("App Key","key",true);secret=field("App Secret","secret",true);
        label("기본 음성 명령으로 작동할 버튼",16,0xff13352e);
        RadioGroup group=new RadioGroup(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        mainTwo=new RadioButton(this);mainTwo.setId(View.generateViewId());mainTwo.setText("2번    ");
        RadioButton mainOne=new RadioButton(this);mainOne.setId(View.generateViewId());mainOne.setText("1번");
        group.addView(mainTwo);group.addView(mainOne);column.addView(group);
        group.check(saved.optBoolean("mainTwo",true)?mainTwo.getId():mainOne.getId());
        one=field("기본 Device ID · 기존 음성 명령","one",false);
        two=field("추가 Device ID · 선택","two",false);
        TextView mapping=label("",14,0xff25433c);
        Runnable update=()->mapping.setText(mainTwo.isChecked()?"기본 ID → 2번  /  추가 ID → 1번":"기본 ID → 1번  /  추가 ID → 2번");
        group.setOnCheckedChangeListener((g,id)->update.run());update.run();
        label("추가 ID가 없어도 두 버튼 모두 직접 조작할 수 있습니다. 설정을 바꾸면 ‘저장 후 연결’을 누르세요.",14,0xff526961);
        label("연결 중에는 Google Home과 Sinric Pro를 통해 원격 명령도 받을 수 있습니다. 집을 비울 때 필요하면 연결을 중지하세요.",14,0xff526961);
        button(row(),"저장 후 연결",this::start,true);
        label("03   설정 백업 및 복원",19,0xff13352e);
        label("업데이트 시 설정은 유지됩니다. 다른 휴대폰으로 옮길 때만 비밀번호로 보호된 백업이 필요합니다.",14,0xff526961);
        LinearLayout files=row();
        button(files,"설정 백업",()->Transfer.pick(this,true),false);
        button(files,"설정 복원",()->Transfer.pick(this,false),false);
        button(row(),"저장 정보 지우기",()->new AlertDialog.Builder(this).setMessage("연결을 중지하고 이 앱의 키와 설정을 지울까요?")
            .setNegativeButton("취소",null).setPositiveButton("지우기",(d,w)->{Recovery.stop(this,"설정 삭제");stopService(new Intent(this,Bridge.class));Vault.clear(this);recreate();}).show(),false);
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
        if(!BluetoothAdapter.checkBluetoothAddress(address())){mac.setError("MAC 주소를 확인하세요");mac.requestFocus();return false;}
        if(checkSelfPermission(BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{BLUETOOTH_CONNECT,BLUETOOTH_SCAN},1);return false;
        }
        return true;
    }
    @Override public void onRequestPermissionsResult(int req,String[] p,int[] results){
        super.onRequestPermissionsResult(req,p,results);
        if(req==1)toast(checkSelfPermission(BLUETOOTH_CONNECT)==0?"허용됐습니다. 버튼을 다시 눌러 주세요.":"주변 기기 권한이 필요합니다.");
    }
    void check(int channel,boolean on){
        if(!ready())return;
        String title=channel+"번 "+(on?"켜기":"끄기")+" · ";
        test=new Ble();test.progress=msg->feedback.setText(title+msg);feedback.setText(title+"연결 중…");
        test.send(this,address(),Wire.code(channel,on,flip.isChecked()),error->{test=null;feedback.setText(title+(error==null?"전송 완료":error));});
    }
    void start(){
        if(!ready())return;
        if(!val(key).matches("[a-zA-Z0-9-]{32,64}")||!val(secret).matches("[!-~]{32,256}")){toast("App Key와 App Secret을 확인하세요.");return;}
        if(!val(one).matches("[a-fA-F0-9]{24}")||(!val(two).isEmpty()&&!val(two).matches("[a-fA-F0-9]{24}"))||val(one).equalsIgnoreCase(val(two))){toast("각 기기의 서로 다른 24자리 Device ID를 확인하세요.");return;}
        try{
            if(!saved.has("client"))saved.put("client",String.format(Locale.ROOT,"02:%02X:%02X:%02X:%02X:%02X",rand(),rand(),rand(),rand(),rand()));
            saved.put("mainTwo",mainTwo.isChecked()).put("mac",address()).put("flip",flip.isChecked()).put("key",val(key)).put("secret",val(secret))
                .put("one",val(one).toLowerCase(Locale.ROOT)).put("two",val(two).toLowerCase(Locale.ROOT));
            Vault.save(this,saved,boot.isChecked());
            Recovery.enable(this,boot.isChecked());
            startForegroundService(new Intent(this,Bridge.class).setAction("manual"));
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(POST_NOTIFICATIONS)!=0)requestPermissions(new String[]{POST_NOTIFICATIONS},2);
            toast("연결 시작 · 상단에서 상태를 확인하세요.");
        }catch(Exception e){toast("설정 저장 또는 연결 시작 실패");}
    }
    int rand(){return new java.security.SecureRandom().nextInt(256);}
    public void onSharedPreferenceChanged(SharedPreferences p,String k){status.setText(Bridge.running?p.getString("status","준비 중"):"연결 중지됨");}
    @Override protected void onResume(){super.onResume();Recovery.resume(this,"앱 열기 · 복구 요청");Vault.prefs(this).registerOnSharedPreferenceChangeListener(this);onSharedPreferenceChanged(Vault.prefs(this),"");}
    @Override protected void onPause(){Vault.prefs(this).unregisterOnSharedPreferenceChangeListener(this);super.onPause();}
    @Override protected void onDestroy(){if(test!=null)test.finish("취소");super.onDestroy();}
}
