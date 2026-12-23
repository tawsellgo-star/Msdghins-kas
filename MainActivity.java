package com.khidmati.app;

import android.database.Cursor;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    LocalDatabase database;
    EditText email,password,fullName,requestTitle,requestDetails;
    Spinner role;
    TextView status,welcome;
    LinearLayout dashboard,items;
    long userId=-1;
    String currentRole="";
    @Override public void onCreate(Bundle b){
        super.onCreate(b); setContentView(R.layout.activity_main);
        database=new LocalDatabase(this);
        email=findViewById(R.id.email);password=findViewById(R.id.password);fullName=findViewById(R.id.fullName);
        role=findViewById(R.id.role);status=findViewById(R.id.status);dashboard=findViewById(R.id.dashboard);
        welcome=findViewById(R.id.welcome);items=findViewById(R.id.items);
        requestTitle=findViewById(R.id.requestTitle);requestDetails=findViewById(R.id.requestDetails);
        ArrayAdapter<String>a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"عميل","فني"});
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);role.setAdapter(a);
        findViewById(R.id.login).setOnClickListener(v->login());
        findViewById(R.id.register).setOnClickListener(v->register());
        findViewById(R.id.action1).setOnClickListener(v->loadDashboard());
        findViewById(R.id.action2).setOnClickListener(v->{userId=-1;dashboard.setVisibility(View.GONE);status.setText("تم تسجيل الخروج");});
        findViewById(R.id.createRequest).setOnClickListener(v->createRequest());
    }
    boolean valid(){
        String e=email.getText().toString().trim(),p=password.getText().toString();
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(e).matches()){status.setText("أدخل بريداً إلكترونياً صحيحاً");return false;}
        if(p.length()<6){status.setText("كلمة المرور يجب ألا تقل عن 6 أحرف");return false;}return true;
    }
    void login(){
        if(!valid())return;
        Cursor c=database.login(email.getText().toString().trim(),password.getText().toString());
        if(c==null){status.setText("بيانات الدخول غير صحيحة أو الحساب موقوف");return;}
        userId=c.getLong(0);String name=c.getString(1);currentRole=c.getString(3);c.close();showDashboard(name);
    }
    void register(){
        if(!valid())return;
        String name=fullName.getText().toString().trim();
        if(name.length()<2){status.setText("أدخل الاسم الكامل");return;}
        currentRole=role.getSelectedItemPosition()==0?"customer":"technician";
        long id=database.register(name,email.getText().toString().trim(),password.getText().toString(),currentRole);
        if(id<0){status.setText("تعذر إنشاء الحساب. ربما البريد مستخدم مسبقاً.");return;}
        userId=id;showDashboard(name);
    }
    void showDashboard(String name){
        dashboard.setVisibility(View.VISIBLE);welcome.setText("مرحباً "+name+" – "+labelRole());
        boolean customer=currentRole.equals("customer");
        requestTitle.setVisibility(customer?View.VISIBLE:View.GONE);requestDetails.setVisibility(customer?View.VISIBLE:View.GONE);
        findViewById(R.id.createRequest).setVisibility(customer?View.VISIBLE:View.GONE);
        loadDashboard();
    }
    String labelRole(){return currentRole.equals("admin")?"مدير النظام":currentRole.equals("technician")?"فني":"عميل";}
    void createRequest(){
        String title=requestTitle.getText().toString().trim(),details=requestDetails.getText().toString().trim();
        if(title.length()<4||details.length()<8){status.setText("أدخل عنواناً وتفاصيل كافية");return;}
        if(database.createRequest(userId,title,details)){status.setText("تم حفظ الطلب محلياً");requestTitle.setText("");requestDetails.setText("");loadDashboard();}
        else status.setText("تعذر حفظ الطلب");
    }
    void loadDashboard(){
        items.removeAllViews();
        if(currentRole.equals("admin")) renderUsers();
        else if(currentRole.equals("customer")) renderServices();
        Cursor c=database.getRequests(currentRole,userId);
        while(c.moveToNext()){
            long id=c.getLong(0);String title=c.getString(1),details=c.getString(2),state=c.getString(3);
            TextView t=new TextView(this);t.setText(title+"\n"+details+"\nالحالة: "+state);
            t.setTextColor(0xff14243A);t.setTextSize(15);t.setPadding(12,16,12,16);items.addView(t);
            if(currentRole.equals("technician")&&state.equals("new")){
                Button accept=new Button(this);accept.setText("قبول الطلب");accept.setOnClickListener(v->change(id,"accepted"));items.addView(accept);
                Button reject=new Button(this);reject.setText("رفض الطلب");reject.setOnClickListener(v->change(id,"rejected"));items.addView(reject);
            } else if(currentRole.equals("technician")&&state.equals("accepted")){
                Button start=new Button(this);start.setText("بدء العمل");start.setOnClickListener(v->change(id,"in_progress"));items.addView(start);
                Button done=new Button(this);done.setText("إنهاء العمل");done.setOnClickListener(v->change(id,"completed"));items.addView(done);
            }
        }c.close();
        if(items.getChildCount()==0){TextView empty=new TextView(this);empty.setText("لا توجد بيانات لعرضها حالياً");empty.setPadding(12,12,12,12);items.addView(empty);}
    }
    void change(long id,String state){
        if(database.updateRequest(id,userId,state)){status.setText("تم تحديث حالة الطلب");loadDashboard();}
        else status.setText("تعذر التحديث أو تم حجز الطلب من فني آخر");
    }
    void renderServices(){
        Cursor s=database.getServices();
        TextView heading=new TextView(this);heading.setText("الخدمات المتاحة");heading.setTextColor(0xff14243A);heading.setTextSize(18);items.addView(heading);
        while(s.moveToNext()){TextView t=new TextView(this);t.setText("• "+s.getString(1)+"\n"+s.getString(2));t.setTextColor(0xff14243A);t.setPadding(8,8,8,8);items.addView(t);}s.close();
    }
    void renderUsers(){
        Cursor u=database.getUsers();
        TextView heading=new TextView(this);heading.setText("إدارة المستخدمين");heading.setTextColor(0xff14243A);heading.setTextSize(18);items.addView(heading);
        while(u.moveToNext()){
            long id=u.getLong(0);String name=u.getString(1),mail=u.getString(2),r=u.getString(3);boolean active=u.getInt(4)==1;
            TextView t=new TextView(this);t.setText(name+" – "+mail+" – "+r+" – "+(active?"نشط":"موقوف"));t.setTextColor(0xff14243A);t.setPadding(8,8,8,8);items.addView(t);
            if(!r.equals("admin")){Button b=new Button(this);b.setText(active?"إيقاف الحساب":"تفعيل الحساب");b.setOnClickListener(v->{database.setUserActive(id,!active);loadDashboard();});items.addView(b);}
        }u.close();
    }
}
