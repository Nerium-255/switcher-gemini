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
    private Consumer<String> callback;
    private byte value;
    private PowerManager.WakeLock lock;
    private boolean writing;
    void send(Context c,String address,byte code,Consumer<String> cb){
        callback=cb;value=code;
        try{
            lock=c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Switcher:BLE");
            lock.acquire(10000);
            BluetoothAdapter a=c.getSystemService(BluetoothManager.class).getAdapter();
            if(a==null||!a.isEnabled()){finish("블루투스를 켜세요");return;}
            g=a.getRemoteDevice(address).connectGatt(c,false,this,BluetoothDevice.TRANSPORT_LE);
            if(g==null){finish("연결 시작 실패");return;}
            h.postDelayed(()->finish("연결 시간 초과 · 거리와 배터리 확인"),8000);
        }catch(Exception e){finish("주변 기기 권한과 주소 확인");}
    }
    @Override public void onConnectionStateChange(BluetoothGatt x,int status,int state){
        h.post(()->{
            if(x!=g)return;
            try{
                if(status!=0||state==BluetoothProfile.STATE_DISCONNECTED)finish("연결 종료 ("+status+")");
                else if(state==BluetoothProfile.STATE_CONNECTED&&!x.discoverServices())finish("서비스 검색 실패");
            }catch(Exception e){finish("블루투스 권한 확인");}
        });
    }
    @Override public void onServicesDiscovered(BluetoothGatt x,int status){
        h.post(()->{
            if(x!=g||writing)return;
            writing=true;
            try{
                BluetoothGattService s=x.getService(SERVICE);
                BluetoothGattCharacteristic t=s==null?null:s.getCharacteristic(CHAR);
                if(status!=0||t==null){finish("스위처 서비스 없음 · 주소 확인");return;}
                int mode=(t.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)!=0?2:1;
                boolean sent;
                if(Build.VERSION.SDK_INT>=33)sent=x.writeCharacteristic(t,new byte[]{value},mode)==0;
                else{t.setWriteType(mode);t.setValue(new byte[]{value});sent=x.writeCharacteristic(t);}
                if(!sent)finish("명령 전송 실패");
            }catch(Exception e){finish("블루투스 쓰기 실패");}
        });
    }
    @Override public void onCharacteristicWrite(BluetoothGatt x,BluetoothGattCharacteristic t,int status){
        h.post(()->{if(x==g && CHAR.equals(t.getUuid()))finish(status==0?null:"전송 오류 "+status);});
    }
    void finish(String error){
        h.removeCallbacksAndMessages(null);
        BluetoothGatt old=g;g=null;
        if(old!=null){try{old.disconnect();old.close();}catch(Exception ignored){}}
        if(lock!=null&&lock.isHeld())lock.release();
        Consumer<String> done=callback;callback=null;
        if(done!=null)done.accept(error);
    }
}
