package kr.switcher.nest;
import java.util.*;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.json.JSONObject;

class Wire {
    static byte code(int channel, boolean on, boolean invert) {
        boolean push = on ^ invert;
        return (byte)(channel == 1 ? (push ? 0 : 1) : (push ? 5 : 3));
    }
    static String sign(String data,String secret) throws Exception {
        Mac m=Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(secret.getBytes(UTF_8),"HmacSHA256"));
        return Base64.getEncoder().encodeToString(m.doFinal(data.getBytes(UTF_8)));
    }
    static boolean isClockFrame(String raw) {
        return raw.length() <= 128 && raw.matches("\\s*\\{\\s*\"timestamp\"\\s*:\\s*[0-9]{1,16}\\s*\\}\\s*");
    }
    static JSONObject unpack(String raw,String secret) throws Exception {
        if(raw.length()>32768) throw new IllegalArgumentException();
        JSONObject envelope=new JSONObject(raw);
        int start=raw.indexOf("\"payload\":");
        int end=raw.lastIndexOf(",\"signature\":");
        String data=(start>=0 && end>start+10)? raw.substring(start+10,end):envelope.getJSONObject("payload").toString();
        String actual=envelope.getJSONObject("signature").getString("HMAC");
        if(!MessageDigest.isEqual(sign(data,secret).getBytes(UTF_8),actual.getBytes(UTF_8))) throw new SecurityException();
        return new JSONObject(data);
    }
    static int route(JSONObject request,JSONObject config){
        String main=config.optString("one"),extra=config.optString("two");
        return config.optBoolean("mainTwo",true)?parse(request,extra,main):parse(request,main,extra);
    }
    static int parse(JSONObject p,String one,String two) {
        if(!"request".equals(p.optString("type")) || !"setPowerState".equals(p.optString("action"))
            || !"device".equals(p.optString("scope","device"))) return 0;
        long stamp=p.optLong("createdAt",0), now=System.currentTimeMillis()/1000;
        if(stamp>100000000000L) stamp/=1000;
        if(stamp!=0 && (stamp<now-90 || stamp>now+90)) return 0;
        String id=p.optString("deviceId");
        int channel=id.isEmpty()?0:id.equals(one)?1:id.equals(two)?2:0;
        JSONObject v=p.optJSONObject("value");
        String state=v==null?"":v.optString("state");
        return "On".equalsIgnoreCase(state)?channel:"Off".equalsIgnoreCase(state)?-channel:0;
    }
    static String wrap(JSONObject p,String secret) throws Exception {
        String data=p.toString();
        return "{\"header\":{\"payloadVersion\":2,\"signatureVersion\":1},\"payload\":"+data+",\"signature\":{\"HMAC\":\""+sign(data,secret)+"\"}}";
    }
    static String response(JSONObject q, boolean ok,String secret) throws Exception {
        JSONObject p=new JSONObject();
        for(String field:new String[]{"action","clientId","deviceId","replyToken","instanceId"})
            if(q.has(field))p.put(field,q.get(field));
        p.put("createdAt",System.currentTimeMillis()/1000).put("type","response").put("scope","device")
            .put("success",ok).put("message",ok?"OK":"Command failed")
            .put("value",ok?q.getJSONObject("value"):new JSONObject());
        return wrap(p,secret);
    }
}
