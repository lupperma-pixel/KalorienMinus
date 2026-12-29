package de.kalorienminus.tagebuch;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.hardware.Camera;
import android.graphics.SurfaceTexture;
import java.io.*;
import java.net.*;
import org.json.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.oned.MultiFormatOneDReader;
public class Main extends Activity {
 WebView w; FrameLayout root; Camera cam; TextureView view; String backup;
 public void onCreate(android.os.Bundle b){
 super.onCreate(b);
 root=new FrameLayout(this);root.setFitsSystemWindows(true);setContentView(root);
 w=new WebView(this); root.addView(w);w.getSettings().setJavaScriptEnabled(true);
 w.getSettings().setAllowFileAccess(false); w.getSettings().setAllowContentAccess(false);w.getSettings().setBlockNetworkLoads(true);
 w.setWebViewClient(new WebViewClient(){public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}});
 w.addJavascriptInterface(new Bridge(),"Device");w.loadUrl("file:///android_asset/index.html");
 }
 void js(String f,String s){runOnUiThread(()->w.evaluateJavascript(f+"("+JSONObject.quote(s)+")",null));}
 public void onBackPressed(){if(view!=null)stop();else js("backApp","");}
 public void onPause(){stop();super.onPause();}
 public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);w.evaluateJavascript("window.theme&&theme()",null);}
 public void onResume(){super.onResume();if(w!=null)w.evaluateJavascript("window.tick&&tick()",null);}
 String read(InputStream is)throws Exception{try(InputStream i=is;ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] a=new byte[8192];int n;while((n=i.read(a))!=-1){o.write(a,0,n);if(o.size()>16000000)throw new IOException();}return o.toString("UTF-8");}}
 public class Bridge{
 @JavascriptInterface public boolean dark(){return (getResources().getConfiguration().uiMode&48)==32;}
 @JavascriptInterface public String load(){return getPreferences(0).getString("data","");}
 @JavascriptInterface public boolean save(String s){return getPreferences(0).edit().putString("data",s).commit();}
 @JavascriptInterface public void close(){runOnUiThread(()->moveTaskToBack(true));}
 @JavascriptInterface public void link(String url,boolean share){runOnUiThread(()->{try{
 if(!url.startsWith("https://"))return;
 startActivity(share?Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,url),null):new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
 }catch(Exception e){js("msg","Link konnte nicht geöffnet werden.");}});}
 @JavascriptInterface public void file(boolean export){runOnUiThread(()->{try{backup=load();
 Intent i=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(export?"application/json":"*/*");
 if(export)i.putExtra(Intent.EXTRA_TITLE,"KalorienMinus.json");startActivityForResult(i,export?11:12);
 }catch(Exception e){js("msg","Dateiauswahl nicht verfügbar.");}});}
 String fetchJson(String url)throws Exception{
 HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
 try{
 c.setConnectTimeout(8000);c.setReadTimeout(12000);
 c.setRequestProperty("User-Agent","KalorienMinus/1.0.2 (Android; de.kalorienminus.tagebuch)");
 c.setRequestProperty("Accept","application/json");
 int status=c.getResponseCode();
 if(status==404&&url.contains("/api/v2/product/"))return "{}";
 if(status!=200)throw new IOException("HTTP "+status);
 return read(c.getInputStream());
 }finally{c.disconnect();}
 }
 @JavascriptInterface public void lookup(String q,boolean barcode,int id){new Thread(()->{
 try{
 String fields="code,product_name,product_name_de,brands,nutriments,quantity";
 String encoded=URLEncoder.encode(q.trim(),"UTF-8");
 if(barcode){
 js("results"+id,fetchJson("https://de.openfoodfacts.org/api/v2/product/"+encoded+".json?fields="+fields));
 return;
 }
 try{
 JSONObject data=new JSONObject(fetchJson("https://search.openfoodfacts.org/search?q="+encoded+"&page_size=15&fields="+fields));
 JSONArray hits=data.optJSONArray("hits");
 if(hits==null||data.optBoolean("timed_out",false))throw new IOException("Invalid search response");
 js("results"+id,new JSONObject().put("products",hits).toString());
 }catch(Exception modernFailure){
 JSONObject data=new JSONObject(fetchJson("https://de.openfoodfacts.org/cgi/search.pl?search_simple=1&action=process&json=1&page_size=15&search_terms="+encoded+"&fields="+fields));
 if(data.optJSONArray("products")==null)throw new IOException("Invalid search response");
 js("results"+id,data.toString());
 }
 }catch(Exception e){js("results"+id,"");}
 }).start();}
 @JavascriptInterface public void scan(){runOnUiThread(()->{if(checkSelfPermission("android.permission.CAMERA")!=0) requestPermissions(new String[]{"android.permission.CAMERA"},1);else camera();});}
 }
 public void onActivityResult(int r,int code,Intent i){if(code!=RESULT_OK||i==null)return;try{
 if(r==11){try(OutputStream s=getContentResolver().openOutputStream(i.getData(),"wt")){s.write(backup.getBytes("UTF-8"));}js("msg","Sicherung gespeichert.");}
 else if(r==12)js("restore",read(getContentResolver().openInputStream(i.getData())));
 }catch(Exception e){js("msg","Dateifehler");}}
 public void onRequestPermissionsResult(int r,String[] p,int[] a){if(a.length>0&&a[0]==0)camera();else js("msg","Kamera gesperrt. Du kannst den Code eintippen.");}
 void stop(){if(cam!=null){cam.setPreviewCallback(null);cam.release();cam=null;}if(view!=null){root.removeViews(1,root.getChildCount()-1);view=null;}}
 void camera(){if(view!=null)return;view=new TextureView(this);root.addView(view);
 Button button=new Button(this);button.setText("Barcode mittig ausrichten   ·   Schließen");button.setOnClickListener(v->stop());root.addView(button,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
 view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
 public void onSurfaceTextureAvailable(SurfaceTexture t,int x,int y){try{
 cam=Camera.open();Camera.Parameters p=cam.getParameters();
 if(p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
 for(Camera.Size s:p.getSupportedPreviewSizes())if(s.width==1280&&s.height==720)p.setPreviewSize(1280,720);
 cam.setParameters(p);cam.setDisplayOrientation(90);cam.setPreviewTexture(t);cam.startPreview();
 Camera.Size s=cam.getParameters().getPreviewSize();
 cam.setPreviewCallback(new Camera.PreviewCallback(){long last;
 public void onPreviewFrame(byte[] data,Camera c){long now=android.os.SystemClock.elapsedRealtime();if(now-last<220)return;last=now;
 try{int h=s.height;byte[] stripe=new byte[h*64];
 for(int j=0;j<64;j++)for(int k=0;k<h;k++)stripe[j*h+k]=data[(s.height-1-k)*s.width+s.width/2-32+j];
 String code=new MultiFormatOneDReader(null).decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(stripe,h,64,0,0,h,64,false)))).getText();
 if(code.matches("[0-9]{8}|[0-9]{12,14}")){stop();js("scanned",code);}
 }catch(Exception ignored){}}});
 }catch(Exception e){stop();js("msg","Kamera nicht verfügbar.");}}
 public boolean onSurfaceTextureDestroyed(SurfaceTexture t){return true;}
 public void onSurfaceTextureSizeChanged(SurfaceTexture t,int x,int y){}
 public void onSurfaceTextureUpdated(SurfaceTexture t){}
 });}
}
