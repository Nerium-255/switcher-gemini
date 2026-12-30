package kr.switcher.nest;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.JSONObject;

public class Bridge extends Service {
    private final Handler h=new Handler(Looper.getMainLooper());
    private final OkHttpClient client=new OkHttpClient.Builder().pingInterval(30,TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build();
    private WebSocket socket;
    private JSONObject cfg;
    private int delay=2;
    private Ble active;
    private final LinkedHashSet<String> recent=new LinkedHashSet<>();
    static volatile boolean running;
    private String status="준비 중";
    static Notification.Builder notificationBuilder(Context context){
        return new Notification.Builder(context,"home")
            .setSmallIcon(R.drawable.ic_status_switch).setColor(0xff215bf4);
    }
    private Notification note(){
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        return notificationBuilder(this)
            .setContentTitle("스위처 홈").setContentText(status).setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Home.class),flags))
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,"중지",
                PendingIntent.getService(this,1,new Intent(this,Bridge.class).setAction("stop"),flags)).build()).build();
    }
    private void status(String line){
        if(line.contains("오류")||line.contains("실패")||line.contains("불일치")||line.contains("초 후 재시도")||line.startsWith("온라인"))Vault.record(this,line);
        status=line;
        Vault.prefs(this).edit().putString("status",line).apply();
        if(running)getSystemService(NotificationManager.class).notify(71,note());
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int f,int id){
        if(i!=null&&"stop".equals(i.getAction())){Recovery.stop(this,"알림에서 중지");stopSelf();return START_NOT_STICKY;}
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("home","연결 상태",NotificationManager.IMPORTANCE_LOW));
        try{startForeground(71,note());}catch(RuntimeException e){
            Vault.record(this,"서비스 시작 제한 · 권한 확인");stopSelf();return START_NOT_STICKY;
        }
        boolean manual=i!=null&&"manual".equals(i.getAction());
        if(!manual && !Recovery.allowed(this)){stopSelf();return START_NOT_STICKY;}
        if(!manual && running)return START_STICKY;
        Vault.record(this,manual?"사용자 연결 요청":"서비스 자동 복구");
        watch();
        running=true;
        shutdown();
        return loadAndConnect(0);
    }
    private int loadAndConnect(int attempt){
        try{
            cfg=Vault.get(this);
            if(cfg.optString("one").isEmpty())throw new Exception();
            delay=2;
            connect();
        }catch(Exception e){
            if(attempt<5 && running && Vault.prefs(this).getBoolean("wanted",false)){
                status("설정 읽기 재시도 · "+(attempt+1)+"/5");
                h.postDelayed(()->loadAndConnect(attempt+1),5000L);return START_STICKY;
            }
            Vault.record(this,"서비스 시작 실패 · 설정과 권한 확인");status("설정을 확인하세요");stopSelf();return START_NOT_STICKY;}
        return START_STICKY;
    }
    private android.net.ConnectivityManager.NetworkCallback monitor;
    private android.net.Network network;
    private final Runnable reconnect=this::connect;
    private void watch(){
        if(monitor!=null)return;
        monitor=new android.net.ConnectivityManager.NetworkCallback(){
            @Override public void onAvailable(android.net.Network n){
                if(!running)return;
                boolean changed=network!=null&&!network.equals(n);
                network=n;
                if(cfg!=null && !cfg.optString("one").isEmpty() && (changed || socket==null) && active==null){
                    Vault.record(Bridge.this,"네트워크 연결 · 서버 재접속");
                    h.removeCallbacks(reconnect);
                    WebSocket old=socket;socket=null;if(old!=null)old.cancel();
                    delay=2;connect();
                }
            }
        };
        try{getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(monitor,h);}
        catch(RuntimeException e){monitor=null;Vault.record(this,"네트워크 변경 감지 불가");}
    }
    private void connect(){
        if(!running||socket!=null)return;
        status("Sinric Pro 연결 중…");
        String second=cfg.optString("two");
        Request req=new Request.Builder().url("wss://ws.sinric.pro/")
            .header("appkey",cfg.optString("key")).header("deviceids",cfg.optString("one")+(second.isEmpty()?"":";"+second))
            .header("platform","Android").header("SDKVersion","1.0.0").header("mac",cfg.optString("client")).build();
        socket=client.newWebSocket(req,new WebSocketListener(){
            @Override public void onOpen(WebSocket ws,Response response){
                h.post(()->{if(socket==ws){delay=2;status("온라인 · 명령 대기 중");}});
            }
            @Override public void onMessage(WebSocket ws,String data){
                h.post(()->{if(socket==ws)receive(ws,data);});
            }
            @Override public void onFailure(WebSocket ws,Throwable t,Response response){
                h.post(()->retry(ws,response==null?"네트워크 확인":"접속 오류 "+response.code()+" · 키와 ID 확인"));
            }
            @Override public void onClosing(WebSocket ws,int n,String reason){
                ws.close(1000,null);h.post(()->retry(ws,"서버 연결 종료 "+n));
            }
        });
    }
    private void retry(WebSocket ws,String message){
        if(socket!=ws||!running)return;
        socket=null;
        if(active!=null)active.finish("서버 연결 끊김");
        status(message+" · "+delay+"초 후 재시도");
        h.postDelayed(reconnect,delay*1000L);delay=Math.min(30,delay*2);
    }
    private void reply(WebSocket ws,JSONObject q,boolean ok){
        if(ws!=socket)return;
        try{if(!ws.send(Wire.response(q,ok,cfg.optString("secret"))))status("응답 전송 실패");}
        catch(Exception e){status("응답 처리 실패");}
    }
    private void receive(WebSocket ws,String raw){
        // Sinric Pro sends an unsigned timestamp-only synchronization frame.
        // Ignore it; never allow unsigned frames to reach device command handling.
        if(Wire.isClockFrame(raw))return;
        JSONObject q;
        try{q=Wire.unpack(raw,cfg.optString("secret"));}
        catch(SecurityException e){status("명령 서명 불일치 · App Key와 Secret 쌍 확인");return;}
        catch(org.json.JSONException | IllegalArgumentException e){status("수신 형식 오류 · 메시지 무시");return;}
        catch(Exception e){status("서명 검증 처리 실패 · 메시지 무시");return;}
        if(!"request".equals(q.optString("type")))return;
        int cmd=Wire.route(q,cfg);
        if(cmd==0||active!=null){reply(ws,q,false);status(cmd==0?"지원하지 않는 명령 또는 ID":"이미 전송 중");return;}
        String token=q.optString("replyToken");
        if(!token.isEmpty()&&!recent.add(token))return;
        if(recent.size()>64)recent.remove(recent.iterator().next());
        String label=Math.abs(cmd)+"번 "+(cmd>0?"켜기":"끄기");
        status(label+" · 연결 중");
        active=new Ble();
        active.progress=notice->{if(socket==ws)status(label+" · "+notice);};
        active.send(this,cfg.optString("mac"),Wire.code(Math.abs(cmd),cmd>0,cfg.optBoolean("flip")),error->{
            active=null;
            if(socket!=ws)return;
            status(label+" · "+(error==null?"전송 완료":error));
            reply(ws,q,error==null);
        });
    }
    private void shutdown(){
        h.removeCallbacksAndMessages(null);
        WebSocket old=socket;socket=null;
        if(old!=null)old.cancel();
        if(active!=null)active.finish("중지");
    }
    @Override public void onDestroy(){
        running=false;shutdown();
        if(monitor!=null)try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(monitor);}catch(RuntimeException ignored){}
        if(Vault.prefs(this).getBoolean("wanted",false))Vault.record(this,"서비스 중단 · 자동 복구 대기");
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
        status("중지됨");super.onDestroy();
    }
}
