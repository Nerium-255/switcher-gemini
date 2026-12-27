package kr.switcher.nest;
import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import java.util.UUID;
import java.util.function.Consumer;

class Ble extends BluetoothGattCallback {
    static final UUID SERVICE=UUID.fromString("0000150b-0000-1000-8000-00805f9b34fb"),
        CHAR=UUID.fromString("000015ba-0000-1000-8000-00805f9b34fb");
    final Handler h=new Handler(Looper.getMainLooper());
    private BluetoothGatt g;
    // Both service and activity dispatch BLE operations on the main thread.
    private static Ble owner;
    private Consumer<String> callback;
    private byte value;
    private PowerManager.WakeLock lock;
    private boolean writing;
    private Context context;
    private String target;
    private int retries;
    private long started;
    Consumer<String> progress;
    void send(Context c,String address,byte code,Consumer<String> cb){
        if(owner!=null){cb.accept("다른 명령 전송 중 · 잠시 후 다시 눌러 주세요");return;}
        owner=this;
        callback=cb;value=code;
        context=c.getApplicationContext();target=address;
        started=SystemClock.elapsedRealtime();
        try{
            lock=c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Switcher:BLE");
            lock.acquire(Retry.BUDGET+2000);
            h.postDelayed(()->finish(writing?"전송 결과 미확인 · 재전송 안 함":"연결 시간 초과 · 거리와 배터리 확인"),Retry.BUDGET);
            connect();
        }catch(Exception e){finish("블루투스 시작 실패");}
    }
    private final Runnable timeout=()->{
        if(!writing && g!=null)failed(-1,"연결 시간 초과");
    };
    private void closeGatt(){
        h.removeCallbacks(timeout);
        BluetoothGatt old=g;g=null;
        if(old!=null){
            try{old.disconnect();}catch(Exception ignored){}
            try{old.close();}catch(Exception ignored){}
        }
    }
    private void failed(int status,String error){
        int wait=Retry.delay(retries,status,writing,SystemClock.elapsedRealtime()-started);
        if(wait<0){finish(error+(writing?" · 전송 결과 미확인":""));return;}
        closeGatt();
        String notice=error+" · 재연결 "+(++retries)+"/3";
        Vault.record(context,notice);
        if(progress!=null)progress.accept(notice);
        h.postDelayed(this::connect,wait);
    }
    private void connect(){
        if(callback==null)return;
        if(SystemClock.elapsedRealtime()-started>=Retry.BUDGET){finish("연결 시간 초과");return;}
        Context c=context;
        String address=target;
        try{
            BluetoothAdapter a=c.getSystemService(BluetoothManager.class).getAdapter();
            if(a==null||!a.isEnabled()){finish("블루투스를 켜세요");return;}
            g=a.getRemoteDevice(address).connectGatt(c,false,this,BluetoothDevice.TRANSPORT_LE);
            if(g==null){failed(-1,"연결 시작 실패");return;}
            h.postDelayed(timeout,4000);
        }catch(Exception e){finish("주변 기기 권한과 주소 확인");}
    }
    @Override public void onConnectionStateChange(BluetoothGatt x,int status,int state){
        h.post(()->{
            if(x==null||x!=g)return;
            try{
                if(status!=0||state==BluetoothProfile.STATE_DISCONNECTED)failed(status,"연결 종료 ("+status+")");
                else if(!writing && state==BluetoothProfile.STATE_CONNECTED&&!x.discoverServices())failed(-1,"서비스 검색 실패");
            }catch(Exception e){finish("블루투스 권한 확인");}
        });
    }
    @Override public void onServicesDiscovered(BluetoothGatt x,int status){
        h.post(()->{
            if(x==null||x!=g||writing)return;
            if(status!=0){failed(status,"서비스 검색 오류 ("+status+")");return;}
            if(SystemClock.elapsedRealtime()-started>=Retry.BUDGET){finish("연결 시간 초과");return;}
            try{
                BluetoothGattService s=x.getService(SERVICE);
                BluetoothGattCharacteristic t=s==null?null:s.getCharacteristic(CHAR);
                if(status!=0||t==null){finish("스위처 서비스 없음 · 주소 확인");return;}
                int mode=(t.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)!=0?2:1;
                h.removeCallbacks(timeout);
                writing=true;
                boolean sent;
                if(Build.VERSION.SDK_INT>=33)sent=x.writeCharacteristic(t,new byte[]{value},mode)==0;
                else{t.setWriteType(mode);t.setValue(new byte[]{value});sent=x.writeCharacteristic(t);}
                if(!sent)finish("명령 전송 실패");
            }catch(Exception e){finish("블루투스 쓰기 실패");}
        });
    }
    @Override public void onCharacteristicWrite(BluetoothGatt x,BluetoothGattCharacteristic t,int status){
        h.post(()->{if(x!=null && x==g && CHAR.equals(t.getUuid()))finish(status==0?null:"전송 오류 "+status);});
    }
    void finish(String error){
        h.removeCallbacksAndMessages(null);
        closeGatt();
        if(callback!=null)Vault.record(context,error==null?"전송 완료 · 재시도 "+retries+"회":error);
        if(lock!=null&&lock.isHeld())lock.release();
        if(owner==this)owner=null;
        Consumer<String> done=callback;callback=null;
        if(done!=null)done.accept(error);
    }
}
