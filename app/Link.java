package local.pixelagent.codex;

import android.webkit.JavascriptInterface;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.*;
import org.json.JSONObject;

/** The pairing secret never enters the WebView. Each call is sent at most once. */
final class Link {
    private final MainActivity activity;
    private final ExecutorService workers = Executors.newFixedThreadPool(3);
    private final File pair;
    private X509Certificate cert;
    private byte[] auth;
    private SSLSocketFactory factory;

    Link(android.content.Context a) {
        activity = a instanceof MainActivity ? (MainActivity)a : null;
        pair = new File(a.getApplicationInfo().dataDir, "pixel.pair");
    }

    private synchronized void initialize() throws Exception {
        if (factory != null) return;
        byte[] bytes = Files.readAllBytes(pair.toPath());
        if (bytes.length < 66 || bytes[64] != '\n') throw new IOException();
        auth = Arrays.copyOf(bytes, 65);
        cert = (X509Certificate)CertificateFactory.getInstance("X.509")
            .generateCertificate(new ByteArrayInputStream(bytes, 65, bytes.length-65));
        KeyStore trust = KeyStore.getInstance(KeyStore.getDefaultType());
        trust.load(null, null);
        trust.setCertificateEntry("local", cert);
        TrustManagerFactory tm = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(trust);
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(null, tm.getTrustManagers(), null);
        factory = tls.getSocketFactory();
    }

    SSLSocket connect(String payload) throws Exception {
        initialize();
        Socket tcp=new Socket();
        try {
            tcp.connect(new InetSocketAddress("127.0.0.1", 38561), 2400);
            tcp.setSoTimeout(50000);
            SSLSocket s = (SSLSocket)factory.createSocket(tcp,"127.0.0.1",38561,true);
            s.setEnabledProtocols(new String[]{"TLSv1.3"});
            SSLParameters params = s.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            s.setSSLParameters(params);
            s.startHandshake();
            cert.checkValidity();
            if (!cert.equals(s.getSession().getPeerCertificates()[0]))
                throw new SSLPeerUnverifiedException("Wrong certificate");
            OutputStream out = new BufferedOutputStream(s.getOutputStream());
            out.write(auth);
            out.write(payload.getBytes(StandardCharsets.UTF_8));
            out.write('\n');
            out.flush();
            return s;
        }catch(Exception e){
            tcp.close();throw e;
        }
    }

    String exchange(String payload) throws Exception {
        try(SSLSocket s=connect(payload)){
            String line=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8)).readLine();
            if(line==null)throw new EOFException();
            return line;
        }
    }

    @JavascriptInterface public String preview(String id){
        try{return android.util.Base64.encodeToString(Files.readAllBytes(Picker.draft(activity,id).toPath()),android.util.Base64.NO_WRAP);}
        catch(Exception ex){return "";}
    }
    @JavascriptInterface public void discard(String id){
        Picker.draft(activity,id).delete();
    }
    private String attach(String payload)throws Exception{
        JSONObject req=new JSONObject(payload);
        if("power".equals(req.optString("op")))throw new IOException();
        org.json.JSONArray list=req.optJSONArray("attachments");
        if(!"send".equals(req.optString("op"))||list==null)return payload;
        long total=0;
        for(int i=0;i<list.length();i++){
            JSONObject f=list.getJSONObject(i);
            if(f.has("px"))continue;
            String id=f.getString("id");
            total+=Picker.draft(activity,id).length();
            if(total>9437184)throw new IOException();
            String data=preview(id);
            if(data.isEmpty())throw new IOException();
            f.put("data",data);
        }
        return req.toString();
    }
    @JavascriptInterface public void call(String id, String payload) {
        if (workers.isShutdown()) return;
        workers.execute(()->{
            String result;
            try {
                String wire=null;
                try{wire=attach(payload);}catch(Exception ignored){}
                result=wire==null?"{\"ok\":false,\"error\":\"附件已失效或超出 9 MiB，请重新选择\"}":exchange(wire);
            } catch (Exception e) {
                result = "{\"ok\":false,\"offline\":true,\"uncertain\":true,\"error\":\"本机连接中断 · " +
                    e.getClass().getSimpleName() + "\"}";
            }
            activity.reply(id,result);
        });
    }

    void close() { workers.shutdownNow(); }
}
