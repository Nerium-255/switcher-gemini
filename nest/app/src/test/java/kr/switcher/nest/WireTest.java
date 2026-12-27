package kr.switcher.nest;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONObject;
class Dummy {}
public class WireTest {
    String secret="test-key";
    JSONObject q() throws Exception {return new JSONObject().put("action","setPowerState").put("deviceId","a")
        .put("type","request").put("replyToken","test").put("value",new JSONObject().put("state","On"));}
    @Test public void routes() throws Exception{
        JSONObject p=q();assertEquals(1,Wire.parse(p,"a","b"));assertEquals(2,Wire.parse(p,"b","a"));
        p.getJSONObject("value").put("state","Off");assertEquals(-1,Wire.parse(p,"a","b"));assertEquals(-2,Wire.parse(p,"b","a"));
        assertEquals(0,Wire.parse(p,"unknown",""));
        p.put("createdAt",123);assertEquals(0,Wire.parse(p,"a",""));
        assertEquals(0,Wire.parse(q().put("action","toggle"),"a",""));
        assertEquals(0,Wire.parse(q().put("value",new JSONObject()),"a",""));
    }
    @Test public void bytes(){
        assertEquals(0,Wire.code(1,true,false));assertEquals(1,Wire.code(1,false,false));
        assertEquals(5,Wire.code(2,true,false));assertEquals(3,Wire.code(2,false,false));
        assertEquals(1,Wire.code(1,true,true));assertEquals(5,Wire.code(2,false,true));
    }
    @Test public void signature() throws Exception{
        assertEquals("97yD9DBThCSxMpjmqm+xQ+9NWaFJRhdZl0edvC0aPNg=",Wire.sign("The quick brown fox jumps over the lazy dog","key"));
        JSONObject request=Wire.unpack(Wire.wrap(q(),secret),secret);
        JSONObject reply=Wire.unpack(Wire.response(request,true,secret),secret);
        assertTrue(reply.getBoolean("success"));assertEquals("test",reply.getString("replyToken"));
        assertFalse(Wire.unpack(Wire.response(request,false,secret),secret).getBoolean("success"));
    }
    @Test(expected=SecurityException.class) public void tamper() throws Exception{Wire.unpack(Wire.wrap(q(),secret).replace("On","Off"),secret);}
    @Test public void clockOnly() throws Exception {
        assertTrue(Wire.isClockFrame("{\"timestamp\":1700000000}"));
        assertTrue(Wire.isClockFrame(" { \"timestamp\" : 1700000000000 } "));
        assertFalse(Wire.isClockFrame("{\"timestamp\":1,\"payload\":{}}"));
        assertFalse(Wire.isClockFrame("{\"timestamp\":\"1\"}"));
        assertFalse(Wire.isClockFrame(Wire.wrap(q(),secret)));
    }
    @Test(expected=SecurityException.class) public void wrongSecret() throws Exception {
        Wire.unpack(Wire.wrap(q(),secret),"different");
    }
    @Test(expected=org.json.JSONException.class) public void unsigned() throws Exception {
        Wire.unpack("{\"timestamp\":1,\"payload\":"+q().toString()+"}",secret);
    }
    @Test public void primaryAndSecondary() throws Exception {
        JSONObject config=new JSONObject().put("one","a");
        JSONObject req=q();
        assertEquals(2,Wire.route(req,config));
        assertEquals(0,Wire.route(req.put("deviceId","b"),config));
        config.put("two","b");
        assertEquals(1,Wire.route(req,config));
        req.getJSONObject("value").put("state","Off");
        assertEquals(-1,Wire.route(req,config));
        assertEquals(-2,Wire.route(req.put("deviceId","a"),config));
        config.put("mainTwo",false);
        assertEquals(-1,Wire.route(req,config));
        assertEquals(-2,Wire.route(req.put("deviceId","b"),config));
    }
}
