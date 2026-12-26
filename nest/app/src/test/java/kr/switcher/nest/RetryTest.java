package kr.switcher.nest;
import org.junit.Test;
import static org.junit.Assert.*;
public class RetryTest {
    @Test public void backoff(){
        assertEquals(400,Retry.delay(0,133,false,0));
        assertEquals(800,Retry.delay(1,133,false,1000));
        assertEquals(1600,Retry.delay(2,133,false,5000));
        assertEquals(-1,Retry.delay(3,133,false,6000));
    }
    @Test public void noReplay(){
        for(int code:new int[]{133,8,62,-1}){
            assertEquals(-1,Retry.delay(0,code,true,100));
            assertEquals(-1,Retry.delay(0,code,false,11000));
            assertTrue(Retry.delay(0,code,false,4000)>0);
        }
        assertEquals(-1,Retry.delay(0,5,false,0));
    }
    @Test public void history(){
        String log="";
        for(int i=0;i<30;i++)log=Retry.prepend("event "+i,log);
        assertEquals(20,log.split("\n").length);
        assertTrue(log.startsWith("event 29\n"));
        assertTrue(log.endsWith("event 10"));
    }
}
