package local.pixelagent.codex;

import java.io.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single producer for the paired range connection. Decoder callbacks are serialized
 * by the descriptor Handler. Keep recent aligned blocks for interleaved A/V reads.
 */
final class VideoWindow implements AutoCloseable {
    interface Source {
        void read(long pos,byte[] buffer,int length)throws IOException;
    }
    static final int BLOCK=1<<20;
    private static final int SLOTS=8,AHEAD=4;
    private final long size;
    private final Source source;
    private final LinkedHashMap<Long,byte[]> pages=new LinkedHashMap<>(SLOTS*2,.75f,true);
    private final Thread loader;
    private long demand=-1,head=-1;
    private boolean closed;
    private IOException failure;

    VideoWindow(long size,Source source){
        this.size=size;this.source=source;
        loader=new Thread(this::fill,"video-prefetch");
        loader.setDaemon(true);
        loader.start();
    }
    synchronized int read(long pos,int length,byte[] dst)throws IOException{
        if(pos<0||length<0||length>dst.length)throw new IOException("Invalid range");
        if(pos>=size||length==0)return 0;
        int total=(int)Math.min(length,size-pos),done=0;
        while(done<total){
            long base=pos-pos%BLOCK;
            int offset=(int)(pos-base),n=Math.min(BLOCK-offset,total-done);
            // Repeated small reads never move the window back to an old block.
            if(head<0||base>head||base<head-BLOCK){
                head=base;notifyAll();
            }
            byte[] page;
            while((page=pages.get(base))==null){
                if(closed)throw new InterruptedIOException("Playback closed");
                if(failure!=null)throw failure;
                demand=base;notifyAll();
                try{wait();}
                catch(InterruptedException e){
                    Thread.currentThread().interrupt();throw new InterruptedIOException();
                }
            }
            System.arraycopy(page,offset,dst,done,n);
            done+=n;pos+=n;
        }
        return total;
    }

    private long next(){
        if(demand>=0)return demand;
        if(head<0)return -1;
        for(int i=1;i<=AHEAD;i++){
            long pos=head+(long)i*BLOCK;
            if(pos<0||pos>=size)break;
            if(!pages.containsKey(pos))return pos;
        }
        return -1;
    }
    private byte[] reserve(){
        if(pages.size()<SLOTS)return new byte[BLOCK];
        // Never evict the active or prefetched window before consumption.
        java.util.Iterator<Map.Entry<Long,byte[]>> it=pages.entrySet().iterator();
        while(it.hasNext()){
            Map.Entry<Long,byte[]> entry=it.next();
            long pos=entry.getKey();
            if(pos<head-BLOCK||pos>head+(long)AHEAD*BLOCK){
                byte[] page=entry.getValue();
                it.remove();
                return page;
            }
        }
        throw new IllegalStateException("No spare video block");
    }
    private void fill(){
        try{
            while(true){
                long pos;byte[] page;
                synchronized(this){
                    while(!closed&&next()<0)wait();
                    if(closed)return;
                    pos=next();page=reserve();
                }
                // Keep all I/O off the descriptor callback and outside its lock.
                source.read(pos,page,(int)Math.min(BLOCK,size-pos));
                synchronized(this){
                    if(closed)return;
                    pages.put(pos,page);
                    if(demand==pos)demand=-1;
                    notifyAll();
                }
            }
        }catch(Exception e){
            synchronized(this){
                failure=e instanceof IOException?(IOException)e:new IOException(e);
                notifyAll();
            }
        }
    }
    @Override public synchronized void close(){
        closed=true;pages.clear();notifyAll();
    }
}
