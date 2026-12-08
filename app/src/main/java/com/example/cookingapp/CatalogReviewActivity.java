package com.example.cookingapp;
import android.content.*;
import com.bumptech.glide.Glide;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.text.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import java.io.*;
import java.util.*;
import okhttp3.*;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CatalogReviewActivity extends AppCompatActivity {
    public static Intent intent(Context c,int id){return new Intent(c,CatalogReviewActivity.class).putExtra("id",id);}
    private String[] pickerTypes;
    private static final long IMAGE_MAX=8L*1024*1024, VIDEO_MAX=50L*1024*1024;
    private ApiService api; private int id,rating; private boolean ready,busy,replace;
    private CatalogInteractions.Item old;
    private EditText comment; private LinearLayout preview; private Button submit,delete;
    private final ArrayList<Uri> selected=new ArrayList<>();
    private final int[] stars={R.id.star1,R.id.star2,R.id.star3,R.id.star4,R.id.star5};
    private final ActivityResultLauncher<String> picker=registerForActivityResult(new ActivityResultContracts.GetMultipleContents(),uris->{
        if(uris==null||uris.isEmpty()||busy||!ready)return;
        lock(true);
        final ArrayList<Uri> candidates=new ArrayList<>(uris);
        final int slots=10-selected.size()-existing();
        new Thread(()->{
            ArrayList<Uri> accepted=new ArrayList<>();
            ArrayList<String> errors=new ArrayList<>();
            for(Uri uri:candidates){
                try{
                    String mime=getContentResolver().getType(uri);
                    long max=mediaLimit(mime);
                    if(pickerTypes!=null&&!Arrays.asList(pickerTypes).contains(mime))throw new IOException("Định dạng không phù hợp với nút đã chọn");
                    try(InputStream in=getContentResolver().openInputStream(uri)){
                        if(in==null)throw new IOException();
                        byte[] buffer=new byte[65536]; long size=0; int n;
                        while((n=in.read(buffer))!=-1){size+=n;if(size>max)throw new MediaTooLarge(mime);}
                        if(size==0)throw new IOException();
                    }
                    if(accepted.size()<slots)accepted.add(uri);
                    else if(!errors.contains("Tối đa 10 tệp đính kèm."))errors.add("Tối đa 10 tệp đính kèm.");
                }catch(MediaTooLarge e){if(!errors.contains(e.getMessage()))errors.add(e.getMessage());}
                catch(Exception e){if(!errors.contains("Có tệp không đọc được hoặc không đúng định dạng."))errors.add("Có tệp không đọc được hoặc không đúng định dạng.");}
            }
            runOnUiThread(()->{if(!alive())return;selected.addAll(accepted);lock(false);renderMedia();
                if(!errors.isEmpty())mediaWarning(String.join("\n",errors));});
        }).start();
    });
    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_catalog_review);
        if(!SessionManager.requireAuthenticated(this))return;
        id=getIntent().getIntExtra("id",-1);api=ApiClient.getAuthenticatedClient(this).create(ApiService.class);
        loadCurrentAvatar();
        comment=findViewById(R.id.edtReviewComment);preview=findViewById(R.id.layoutMediaPreview);submit=findViewById(R.id.btnSubmitReview);submit.setEnabled(false);
        comment.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        comment.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int d){} public void onTextChanged(CharSequence s,int a,int b,int c){((TextView)findViewById(R.id.tvCharCount)).setText(s.length()+" / 500 ký tự");}public void afterTextChanged(Editable e){}});
        for(int i=0;i<5;i++){final int n=i+1;findViewById(stars[i]).setOnClickListener(v->{rating=n;paint();});}paint();
        findViewById(R.id.btnCancelReview).setOnClickListener(v->{if(!busy)finish();});
        findViewById(R.id.btnAddPicture).setOnClickListener(v->{if(ready&&!busy)openPicker(new String[]{"image/jpeg","image/png","image/webp"});});
        findViewById(R.id.btnAddVideo).setOnClickListener(v->{if(ready&&!busy)openPicker(new String[]{"video/mp4"});});
        submit.setOnClickListener(v->send());delete=findViewById(R.id.catalogDeleteReview);delete.setOnClickListener(v->{if(old!=null&&!busy)new AlertDialog.Builder(this).setMessage("Xóa đánh giá của bạn?").setNegativeButton("Hủy",null).setPositiveButton("Xóa",(d,w)->remove()).show();});
        api.getCatalogRecipeDetail(id).enqueue(new Callback<CatalogRecipeDetailResponse>(){public void onResponse(Call<CatalogRecipeDetailResponse> c,Response<CatalogRecipeDetailResponse> r){if(!alive())return;if(!ok(r))return;CatalogRecipeDetailResponse x=r.body();CatalogMediaRenderer.bindCover(findViewById(R.id.catalogReviewCover),x.cover_image_url);((TextView)findViewById(R.id.catalogReviewTitle)).setText(x.title);((TextView)findViewById(R.id.catalogReviewInfo)).setText(x.cooking_time+" phút • "+x.difficulty+" • "+(x.average_rating==null?"Chưa đánh giá":x.average_rating+" ★"));loadMine();}public void onFailure(Call<CatalogRecipeDetailResponse> c,Throwable t){toast("Không tải được công thức");}});
    }
    private void openPicker(String[] types){pickerTypes=types;picker.launch("*/*");}
    private static long mediaLimit(String mime)throws IOException{
        if("video/mp4".equals(mime))return VIDEO_MAX;
        if(Arrays.asList("image/jpeg","image/png","image/webp").contains(mime))return IMAGE_MAX;
        throw new IOException("Định dạng không hợp lệ");
    }
    private static class MediaTooLarge extends IOException{
        MediaTooLarge(String mime){super("video/mp4".equals(mime)?"Video vượt quá dung lượng tối đa 50 MiB.":"Ảnh vượt quá dung lượng tối đa 8 MiB.");}
    }
    private void mediaWarning(String message){
        if(!alive())return;
        new AlertDialog.Builder(this).setTitle("Không thể thêm media")
            .setMessage(message+"\nVui lòng chọn ảnh hoặc video khác.")
            .setNegativeButton("Đóng",null)
            .setPositiveButton("Chọn lại",(d,w)->{if(ready&&!busy&&pickerTypes!=null)openPicker(pickerTypes);}).show();
    }
    private void loadCurrentAvatar() {
        api.getMyProfile().enqueue(new Callback<Profile>() {
            @Override public void onResponse(Call<Profile> call, Response<Profile> response) {
                if (!alive() || !response.isSuccessful() || response.body() == null) return;
                String url;
                try { url = ApiClient.resolveUrl(response.body().getAvatarUrl()); }
                catch (IllegalArgumentException e) { return; }
                for (int viewId : new int[]{R.id.catalogRatingAvatar, R.id.catalogCommentAvatar}) {
                    ImageView avatar = findViewById(viewId);
                    Glide.with(CatalogReviewActivity.this).load(url)
                            .placeholder(R.drawable.face_panda).error(R.drawable.face_panda)
                            .fallback(R.drawable.face_panda).circleCrop().into(avatar);
                }
            }
            @Override public void onFailure(Call<Profile> call, Throwable t) {
                // Keep the default avatar if profile loading fails.
            }
        });
    }
    private void loadMine(){api.catalogReviews(id,1,0,null,true).enqueue(new Callback<CatalogInteractions.Page>(){public void onResponse(Call<CatalogInteractions.Page> c,Response<CatalogInteractions.Page> r){if(!alive()||!ok(r))return;if(r.body().data!=null&&!r.body().data.isEmpty()){old=r.body().data.get(0);rating=old.rating;comment.setText(old.content);delete.setVisibility(View.VISIBLE);}ready=true;submit.setEnabled(true);paint();renderMedia();}public void onFailure(Call<CatalogInteractions.Page> c,Throwable t){toast("Không tải được đánh giá của bạn");}});}
    private boolean alive(){return !isFinishing()&&!isDestroyed();}
    private boolean ok(Response<?> r){if(r.code()==401){SessionManager.redirectToLogin(this);return false;}if(!r.isSuccessful()||r.body()==null){toast("Lỗi máy chủ ("+r.code()+")");return false;}return true;}
    private void toast(String s){if(alive())Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private void paint(){for(int i=0;i<5;i++){ImageView v=findViewById(stars[i]);v.setBackgroundResource(i<rating?R.drawable.bg_button_green:R.drawable.bg_pill_white);}((TextView)findViewById(R.id.catalogStarLabel)).setText(rating==0?"Chọn số sao":rating+" sao");}
    private int existing(){return replace||old==null||old.media_list==null?0:old.media_list.size();}
    private void renderMedia(){CatalogMediaRenderer.clearContainer(preview);if(existing()>0){LinearLayout box=new LinearLayout(this);box.setOrientation(1);preview.addView(box);CatalogMediaRenderer.render(box,old.media_list);Button clear=new Button(this);clear.setText("Xóa media cũ");preview.addView(clear);clear.setOnClickListener(v->{if(!busy){replace=true;renderMedia();}});}for(Uri uri:new ArrayList<>(selected)){Button item=new Button(this);item.setText("Tệp đã chọn – nhấn để bỏ");preview.addView(item);item.setOnClickListener(v->{if(!busy){selected.remove(uri);renderMedia();}});}}
    private void lock(boolean value){busy=value;submit.setEnabled(ready&&!value);delete.setEnabled(!value);comment.setEnabled(!value);}
    private void remove(){lock(true);api.deleteCatalogInteraction(id,"reviews",old.id).enqueue(new Callback<Map<String,String>>(){public void onResponse(Call<Map<String,String>> c, Response<Map<String,String>> r){if(!alive())return;lock(false);if(ok(r))finish();}public void onFailure(Call<Map<String,String>> c, Throwable t){if(alive()){lock(false);toast("Không xóa được đánh giá");}}});}
    private void send(){if(!ready||busy)return;if(rating<1){toast("Chọn số sao");return;}final String text=comment.getText().toString().trim();final int score=rating;final boolean clear=replace;final ArrayList<Uri> uris=new ArrayList<>(selected);lock(true);
        new Thread(()->{ArrayList<File> temp=new ArrayList<>();try{MultipartBody.Builder b=new MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("content",text).addFormDataPart("rating",String.valueOf(score));if(old!=null)b.addFormDataPart("replace_media",String.valueOf(clear));for(Uri uri:uris){String mime=getContentResolver().getType(uri);if(mime==null||!Arrays.asList("image/jpeg","image/png","image/webp","video/mp4").contains(mime))throw new IOException();File f=File.createTempFile("catalog_",".tmp",getCacheDir());temp.add(f);long max=mediaLimit(mime);try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){if(in==null)throw new IOException();byte[] buffer=new byte[65536];int n;long size=0;while((n=in.read(buffer))!=-1){size+=n;if(size>max)throw new MediaTooLarge(mime);out.write(buffer,0,n);}}b.addFormDataPart("files",f.getName(),RequestBody.create(MediaType.parse(mime),f));}Response<CatalogInteractions.Item> r=(old==null?api.createCatalogInteraction(id,"reviews",b.build()):api.editCatalogInteraction(id,"reviews",old.id,b.build())).execute();runOnUiThread(()->{if(!alive())return;lock(false);if(r.code()==413){mediaWarning("Media vượt quá dung lượng máy chủ cho phép.");return;}if(ok(r))finish();});}catch(MediaTooLarge e){runOnUiThread(()->{if(alive()){lock(false);mediaWarning(e.getMessage()+" Hãy bỏ tệp quá lớn khỏi danh sách đã chọn.");}});}catch(Exception e){runOnUiThread(()->{if(alive()){lock(false);toast("Không gửi được đánh giá hoặc media");}});}finally{for(File f:temp)f.delete();}}).start();}
}
