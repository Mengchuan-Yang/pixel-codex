package local.pixelagent.codex;

import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class VideoWindowTest {
    private static final int B=VideoWindow.BLOCK;
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    private static byte value(long pos){return (byte)(pos^(pos>>20)^(pos>>32));}
    private static void verify(VideoWindow w,long pos,int n)throws IOException{
        byte[] data=new byte[n];
        check(w.read(pos,n,data)==n);
        for(int i=0;i<n;i++)check(data[i]==value(pos+i));
    }
    public static void main(String[] args)throws Exception{
        AtomicInteger reads=new AtomicInteger();
        CountDownLatch ahead=new CountDownLatch(5),block=new CountDownLatch(1);
        long end=(5L<<30)+153;
        try(VideoWindow window=new VideoWindow(end,(pos,page,n)->{
            check(pos%B==0&&n<=B&&pos+n<=end);
            reads.incrementAndGet();
            for(int i=0;i<n;i++)page[i]=value(pos+i);
            ahead.countDown();
        })){
            verify(window,0,31);
            check(ahead.await(5,TimeUnit.SECONDS));
            check(reads.get()==5);
            verify(window,B-55,800);
            verify(window,0,4096);
            verify(window,2*B,500);
            verify(window,end-156,156);
            verify(window,B*32L+61,200);
            verify(window,end-7,7);
            check(window.read(end,10,new byte[10])==0);
            check(window.read(end-10,15,new byte[15])==10);
            verify(window,1,32);
        }
        try(VideoWindow window=new VideoWindow(B,(p,b,n)->{throw new IOException("changed");})){
            try{verify(window,0,100);throw new AssertionError();}
            catch(IOException expected){check("changed".equals(expected.getMessage()));}
        }
        CountDownLatch busy=new CountDownLatch(1);
        VideoWindow pending=new VideoWindow(2*B,(p,b,n)->{
            busy.countDown();
            try{block.await(2,TimeUnit.SECONDS);}catch(InterruptedException ex){throw new IOException(ex);}
        });
        FutureTask<Boolean> waiter=new FutureTask<>(()->{
            try{verify(pending,0,10);return false;}catch(InterruptedIOException expected){return true;}
        });
        new Thread(waiter).start();
        check(busy.await(3,TimeUnit.SECONDS));
        pending.close();
        try{check(waiter.get(1,TimeUnit.SECONDS));}finally{block.countDown();}
        System.out.println("PASS video read-ahead, nonsequential and 64-bit reads, EOF, I/O failure and cancellation");
    }
}
