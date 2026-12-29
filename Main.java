package de.kalorienminus.tagebuch;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import android.hardware.Camera;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import java.io.*;
import java.net.*;
import org.json.*;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.oned.MultiFormatOneDReader;
public class Main extends Activity {
 WebView w; FrameLayout root; Camera cam; TextureView view; String backup;
 FrameLayout scanner; Button torchButton; boolean torchOn;
 int oldSystemUi,oldStatusColor,oldNavigationColor; Drawable oldDecorBackground;
 static final int SCAN_TEAL=0xff75e2cd, SCAN_DARK=0xff102323;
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
 c.setRequestProperty("User-Agent","KalorienMinus/1.0.4 (Android; de.kalorienminus.tagebuch)");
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
 int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
 GradientDrawable rounded(int fill,float radius,int border){
  GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(border!=0)d.setStroke(dp(1),border);return d;
 }
 Button scannerButton(String label,int color,int fill){
  Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setTextColor(color);b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(12),0,dp(12),0);b.setBackground(rounded(fill,16,0));b.setElevation(0);b.setStateListAnimator(null);
  return b;
 }
 class ScanOverlay extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  ScanOverlay(){super(Main.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);float width=getWidth(),height=getHeight();if(width<=0||height<=0)return;
   float fw=Math.min(width-dp(48),dp(340)),fh=Math.min(dp(150),height*.27f);
   float cx=width/2,cy=height/2;RectF r=new RectF(cx-fw/2,cy-fh/2,cx+fw/2,cy+fh/2);
   Path shade=new Path();shade.setFillType(Path.FillType.EVEN_ODD);shade.addRect(0,0,width,height,Path.Direction.CW);shade.addRoundRect(r,dp(21),dp(21),Path.Direction.CW);
   p.setStyle(Paint.Style.FILL);p.setColor(0x9e071719);c.drawPath(shade,p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(0x9fffffff);c.drawRoundRect(r,dp(21),dp(21),p);
   p.setColor(SCAN_TEAL);p.setStrokeWidth(dp(3));p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
   float len=dp(27),rad=dp(17);
   Path corners=new Path();
   corners.moveTo(r.left,r.top+len);corners.lineTo(r.left,r.top+rad);corners.quadTo(r.left,r.top,r.left+rad,r.top);corners.lineTo(r.left+len,r.top);
   corners.moveTo(r.right-len,r.top);corners.lineTo(r.right-rad,r.top);corners.quadTo(r.right,r.top,r.right,r.top+rad);corners.lineTo(r.right,r.top+len);
   corners.moveTo(r.right,r.bottom-len);corners.lineTo(r.right,r.bottom-rad);corners.quadTo(r.right,r.bottom,r.right-rad,r.bottom);corners.lineTo(r.right-len,r.bottom);
   corners.moveTo(r.left+len,r.bottom);corners.lineTo(r.left+rad,r.bottom);corners.quadTo(r.left,r.bottom,r.left,r.bottom-rad);corners.lineTo(r.left,r.bottom-len);c.drawPath(corners,p);
   p.setStrokeWidth(dp(1.5f));p.setColor(0xdd75e2cd);c.drawLine(r.left+dp(12),cy,r.right-dp(12),cy,p);
  }
 }
 void scannerBars(boolean enabled){
  Window window=getWindow();View decor=window.getDecorView();
  if(enabled){
   oldSystemUi=decor.getSystemUiVisibility();oldStatusColor=window.getStatusBarColor();oldNavigationColor=window.getNavigationBarColor();oldDecorBackground=decor.getBackground();
   decor.setBackgroundColor(SCAN_DARK);decor.setSystemUiVisibility(oldSystemUi&~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));window.setStatusBarColor(SCAN_DARK);window.setNavigationBarColor(SCAN_DARK);
  }else{
   decor.setBackground(oldDecorBackground);decor.setSystemUiVisibility(oldSystemUi);window.setStatusBarColor(oldStatusColor);window.setNavigationBarColor(oldNavigationColor);
  }
 }
 void stop(){
  Camera released=cam;cam=null;
  if(released!=null){try{released.setPreviewCallback(null);}catch(Exception ignored){}try{released.stopPreview();}catch(Exception ignored){}try{released.release();}catch(Exception ignored){}}
  TextureView oldView=view;view=null;
  if(oldView!=null)oldView.setSurfaceTextureListener(null);
  if(scanner!=null){FrameLayout panel=scanner;scanner=null;root.removeView(panel);scannerBars(false);}
  torchOn=false;torchButton=null;
 }
 void toggleTorch(){
  if(cam==null||torchButton==null)return;
  try{
   Camera.Parameters p=cam.getParameters();
   if(p.getSupportedFlashModes()==null||!p.getSupportedFlashModes().contains(Camera.Parameters.FLASH_MODE_TORCH))return;
   boolean next=!torchOn;p.setFlashMode(next?Camera.Parameters.FLASH_MODE_TORCH:Camera.Parameters.FLASH_MODE_OFF);cam.setParameters(p);torchOn=next;
   torchButton.setText(torchOn?"Licht aus":"Licht an");torchButton.setTextColor(torchOn?SCAN_DARK:Color.WHITE);torchButton.setBackground(rounded(torchOn?SCAN_TEAL:0xd92b4141,16,0));
  }catch(Exception e){torchButton.setEnabled(false);torchButton.setText("Licht nicht verfügbar");}
 }
 void fitCameraPreview(Camera.Size size){
  if(view==null||view.getWidth()==0||view.getHeight()==0)return;
  float displayRatio=(float)view.getWidth()/view.getHeight(),cameraRatio=(float)size.height/size.width;
  Matrix transform=new Matrix();transform.setScale(Math.max(1,cameraRatio/displayRatio),Math.max(1,displayRatio/cameraRatio),view.getWidth()/2f,view.getHeight()/2f);view.setTransform(transform);
 }
 void camera(){
  if(view!=null)return;
  scannerBars(true);scanner=new FrameLayout(this);scanner.setBackgroundColor(SCAN_DARK);root.addView(scanner,new FrameLayout.LayoutParams(-1,-1));
  view=new TextureView(this);scanner.addView(view,new FrameLayout.LayoutParams(-1,-1));scanner.addView(new ScanOverlay(),new FrameLayout.LayoutParams(-1,-1));
  LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.HORIZONTAL);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(20),dp(16),dp(16),dp(12));
  TextView title=new TextView(this);title.setText("Barcode scannen");title.setTextSize(23);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);title.setTextColor(Color.WHITE);
  header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
  Button close=scannerButton("×",Color.WHITE,0xcc2b4141);close.setTextSize(28);close.setPadding(0,0,0,0);close.setContentDescription("Scanner schließen");close.setOnClickListener(v->stop());header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
  scanner.addView(header,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
  TextView guide=new TextView(this);guide.setText("Halte den Barcode in den Rahmen.");guide.setTextColor(Color.WHITE);guide.setTextSize(15);guide.setGravity(Gravity.CENTER);guide.setPadding(dp(16),dp(8),dp(16),dp(8));guide.setBackground(rounded(0xd91b3333,18,0));
  FrameLayout.LayoutParams guideParams=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);scanner.addView(guide,guideParams);guide.setTranslationY(dp(105));
  LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);actions.setGravity(Gravity.CENTER);actions.setPadding(dp(4),dp(4),dp(4),dp(4));actions.setBackground(rounded(0xe9162b2b,24,0));
  torchButton=scannerButton("Licht an",Color.WHITE,0xd92b4141);torchButton.setVisibility(View.GONE);torchButton.setOnClickListener(v->toggleTorch());LinearLayout.LayoutParams torchParams=new LinearLayout.LayoutParams(0,dp(52),1);torchParams.rightMargin=dp(6);actions.addView(torchButton,torchParams);
  Button manual=scannerButton("Code eingeben",SCAN_DARK,SCAN_TEAL);manual.setOnClickListener(v->{stop();js("barcodeEntry","");});actions.addView(manual,new LinearLayout.LayoutParams(0,dp(52),1));
  FrameLayout.LayoutParams bottom=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);bottom.setMargins(dp(20),0,dp(20),dp(22));scanner.addView(actions,bottom);
  view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
   public void onSurfaceTextureAvailable(SurfaceTexture t,int x,int y){try{
    if(view==null)return;
    cam=Camera.open();Camera.Parameters p=cam.getParameters();
    if(p.getSupportedFocusModes()!=null&&p.getSupportedFocusModes().contains("continuous-picture"))p.setFocusMode("continuous-picture");
    for(Camera.Size s:p.getSupportedPreviewSizes())if(s.width==1280&&s.height==720)p.setPreviewSize(1280,720);
    boolean flash=p.getSupportedFlashModes()!=null&&p.getSupportedFlashModes().contains(Camera.Parameters.FLASH_MODE_TORCH)&&p.getSupportedFlashModes().contains(Camera.Parameters.FLASH_MODE_OFF);
    if(flash)p.setFlashMode(Camera.Parameters.FLASH_MODE_OFF);
    cam.setParameters(p);cam.setDisplayOrientation(90);cam.setPreviewTexture(t);cam.startPreview();
    Camera.Size s=cam.getParameters().getPreviewSize();fitCameraPreview(s);if(torchButton!=null)torchButton.setVisibility(flash?View.VISIBLE:View.GONE);
    cam.setPreviewCallback(new Camera.PreviewCallback(){long last;
     public void onPreviewFrame(byte[] data,Camera c){long now=android.os.SystemClock.elapsedRealtime();if(now-last<220||c!=cam)return;last=now;
      try{int h=s.height;byte[] stripe=new byte[h*64];
       for(int j=0;j<64;j++)for(int k=0;k<h;k++)stripe[j*h+k]=data[(s.height-1-k)*s.width+s.width/2-32+j];
       String code=new MultiFormatOneDReader(null).decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(stripe,h,64,0,0,h,64,false)))).getText();
       if(code.matches("[0-9]{8}|[0-9]{12,14}")){stop();js("scanned",code);}
      }catch(Exception ignored){}
     }
    });
   }catch(Exception e){stop();js("msg","Kamera nicht verfügbar.");}}
   public boolean onSurfaceTextureDestroyed(SurfaceTexture t){if(view!=null)stop();return true;}
   public void onSurfaceTextureSizeChanged(SurfaceTexture t,int x,int y){if(cam!=null)try{fitCameraPreview(cam.getParameters().getPreviewSize());}catch(Exception ignored){}}
   public void onSurfaceTextureUpdated(SurfaceTexture t){}
  });
 }
}
