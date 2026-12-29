package local.pixelagent.codex;

import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.webkit.JavascriptInterface;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class MessageTools {
    private final MainActivity a;
    private TextToSpeech tts;
    private boolean closed;
    MessageTools(MainActivity a){this.a=a;}
    void close(){closed=true;if(tts!=null)tts.shutdown();}
    @JavascriptInterface public void copy(String text){
        a.runOnUiThread(()->a.getSystemService(android.content.ClipboardManager.class)
            .setPrimaryClip(ClipData.newPlainText("Pixel Codex",text)));
    }
    @JavascriptInterface public void visit(String url){
        a.runOnUiThread(()->{
            Uri u=Uri.parse(url);
            if(u.getHost()==null || !("https".equals(u.getScheme())||"http".equals(u.getScheme())))return;
            try{a.startActivity(new Intent(Intent.ACTION_VIEW,u).addCategory(Intent.CATEGORY_BROWSABLE));}
            catch(RuntimeException ex){a.js("toast('没有可用的浏览器')");}
        });
    }
    private void read(String s){
        if(closed)return;
        tts.stop();
        for(int i=0;i<s.length();){
            int end=Math.min(i+3000,s.length());
            if(end<s.length()&&Character.isHighSurrogate(s.charAt(end-1)))end--;
            if(tts.speak(s.substring(i,end),TextToSpeech.QUEUE_ADD,null,"read"+i)==TextToSpeech.ERROR){
                a.js("toast('朗读失败，请检查系统语音服务')");break;
            }
            i=end;
        }
    }
    @JavascriptInterface public void speak(String s){
        a.runOnUiThread(()->{
            if(tts!=null)read(s);
            else if(!s.isEmpty())tts=new TextToSpeech(a,status->a.runOnUiThread(()->{
                if(status==TextToSpeech.SUCCESS)read(s);
                else a.js("toast('系统语音服务不可用')");
            }));
        });
    }
    @JavascriptInterface public void exportReply(String text,String ext){
        if(!ext.matches("md|pdf|png")||text.length()>500000)return;
        new Thread(()->{
            Uri uri=null;
            ContentResolver cr=a.getContentResolver();
            try{
                String name="PixelCodex-"+System.currentTimeMillis()+"."+ext;
                ContentValues v=new ContentValues();
                v.put("_display_name",name);
                v.put("mime_type",ext.equals("pdf")?"application/pdf":ext.equals("png")?"image/png":"text/markdown");
                v.put("is_pending",1);
                uri=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
                try(OutputStream out=cr.openOutputStream(uri)){
                    if(ext.equals("md"))out.write(text.getBytes(StandardCharsets.UTF_8));
                    else render(out,text,ext.equals("png"));
                }
                v.clear();v.put("is_pending",0);cr.update(uri,v,null,null);
                a.js("toast('已保存到下载目录 · "+name+"')");
            }catch(Exception ex){
                if(uri!=null)cr.delete(uri,null,null);
                a.js("toast('导出失败，长回复请使用 PDF 或 Markdown')");
            }
        },"export").start();
    }
    private static void render(OutputStream out,String text,boolean image) throws IOException{
        TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);p.setTextSize(25);
        StaticLayout l=StaticLayout.Builder.obtain(text,0,text.length(),p,896).setLineSpacing(6,1).build();
        if(image){
            if(l.getHeight()>11500)throw new IOException();
            Bitmap b=Bitmap.createBitmap(992,l.getHeight()+96,Bitmap.Config.ARGB_8888);
            try{
                Canvas c=new Canvas(b);c.drawColor(Color.WHITE);c.translate(48,48);l.draw(c);
                if(!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
            }finally{b.recycle();}
        }else {PdfDocument doc=new PdfDocument();try{
            int line=0,num=0;
            while(line<l.getLineCount()){
                int top=l.getLineTop(line);
                do{line++;}while(line<l.getLineCount()&&l.getLineBottom(line)-top<1300);
                PdfDocument.Page page=doc.startPage(new PdfDocument.PageInfo.Builder(496,704,++num).create());
                Canvas c=page.getCanvas();c.scale(.5f,.5f);c.translate(48,48-top);
                c.clipRect(0,top,896,l.getLineTop(line));l.draw(c);doc.finishPage(page);
            }
            doc.writeTo(out);
            }finally{doc.close();}
        }
    }
}
