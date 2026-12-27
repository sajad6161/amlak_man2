package ir.amlak.manager

import android.app.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import android.os.Bundle
import android.content.*
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.io.*
import java.util.zip.*

private const val TEAL = 0xFF0F766E.toInt()
private const val BG = 0xFFF4F7F6.toInt()
private const val DARK = 0xFF173B39.toInt()

data class Property(val id: Long, val title: String, val deal: String, val status: String, val price: String, val deposit: String, val rent: String, val area: String, val rooms: String, val address: String, val phone: String, val note: String, val photo: String)

class Db(context: Context) : SQLiteOpenHelper(context, "amlak.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) { db.execSQL("CREATE TABLE properties(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,deal TEXT,status TEXT,price TEXT,deposit TEXT,rent TEXT,area TEXT,rooms TEXT,address TEXT,phone TEXT,note TEXT,photo TEXT)") }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun all(): List<Property> {
        val out = mutableListOf<Property>(); readableDatabase.rawQuery("SELECT * FROM properties ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out.add(Property(c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getString(3) ?: "", c.getString(4) ?: "", c.getString(5) ?: "", c.getString(6) ?: "", c.getString(7) ?: "", c.getString(8) ?: "", c.getString(9) ?: "", c.getString(10) ?: "", c.getString(11) ?: "", c.getString(12) ?: ""))
        }; return out
    }
    fun save(p: Property) {
        val v = android.content.ContentValues().apply { put("title",p.title); put("deal",p.deal); put("status",p.status); put("price",p.price); put("deposit",p.deposit); put("rent",p.rent); put("area",p.area); put("rooms",p.rooms); put("address",p.address); put("phone",p.phone); put("note",p.note); put("photo",p.photo) }
        if (p.id == 0L) writableDatabase.insert("properties", null, v) else writableDatabase.update("properties",v,"id=?", arrayOf(p.id.toString()))
    }
    fun delete(id: Long) { writableDatabase.delete("properties", "id=?", arrayOf(id.toString())) }
}

class MainActivity : AppCompatActivity() {
    private lateinit var db: Db
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var filter: Spinner
    private var photoTarget: ((String)->Unit)? = null
    private val photoPicker = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri -> if (uri != null) photoTarget?.invoke(copyPhoto(uri)) }
    private val backupCreate = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri -> if (uri != null) exportBackup(uri) }
    private val backupOpen = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) importBackup(uri) }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); db = Db(this); window.statusBarColor = DARK; buildUi() }
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    private fun text(s:String,size:Float=14f,color:Int=DARK,bold:Boolean=false): TextView = TextView(this).apply { text=s; textSize=size; setTextColor(color); if(bold) setTypeface(typeface, android.graphics.Typeface.BOLD); gravity=Gravity.CENTER_VERTICAL }
    private fun button(s:String, action:()->Unit): Button = Button(this).apply { text=s; isAllCaps=false; setTextColor(Color.WHITE); backgroundTintList=android.content.res.ColorStateList.valueOf(TEAL); setOnClickListener{action()} }
    private fun buildUi() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(BG); layoutDirection=View.LAYOUT_DIRECTION_RTL }
        val header=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),dp(18),dp(20),dp(16)); setBackgroundColor(DARK) }
        header.addView(text("مدیریت املاک",24f,Color.WHITE,true)); header.addView(text("سامانه آفلاین ثبت و پیگیری فایل‌ها",13f,0xFFD4E7E4.toInt()))
        root.addView(header)
        val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(12),dp(8),dp(12),dp(4)) }
        actions.addView(button("＋ ثبت ملک") { showForm(null) }, LinearLayout.LayoutParams(0,dp(48),1f))
        actions.addView(Space(this),LinearLayout.LayoutParams(dp(8),1))
        actions.addView(button("پشتیبان‌گیری") { backupCreate.launch("amlak-backup.zip") })
        root.addView(actions)
        val restore=TextView(this).apply { text="بازیابی نسخه پشتیبان"; setTextColor(TEAL); gravity=Gravity.END; setPadding(dp(16),dp(4),dp(18),dp(8)); setOnClickListener{backupOpen.launch(arrayOf("application/zip","application/octet-stream"))} }
        root.addView(restore)
        search=EditText(this).apply { hint="جست‌وجو در عنوان، آدرس یا تلفن..."; textSize=14f; singleLine=true; setPadding(dp(14),0,dp(14),0); setBackgroundColor(Color.WHITE) }
        root.addView(search,LinearLayout.LayoutParams(-1,dp(48)).apply { setMargins(dp(14),dp(4),dp(14),dp(8)) })
        filter=Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("همه فایل‌ها","فروش","رهن کامل","رهن و اجاره","اجاره")); onItemSelectedListener=object:AdapterView.OnItemSelectedListener{override fun onNothingSelected(p:AdapterView<*>?){};override fun onItemSelected(p:AdapterView<*>?,v:View?,pos:Int,id:Long){render()}} }
        root.addView(filter,LinearLayout.LayoutParams(-1,dp(44)).apply { setMargins(dp(14),0,dp(14),dp(8)) })
        val scroll=ScrollView(this); list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(14),dp(4),dp(14),dp(20)) }; scroll.addView(list); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        search.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render()};override fun afterTextChanged(s:android.text.Editable?) {}})
        setContentView(root); render()
    }
    private fun render() {
        if (!::list.isInitialized) return
        list.removeAllViews(); val q=search.text.toString().trim(); val f=filter.selectedItem?.toString() ?: "همه فایل‌ها"
        val items=db.all().filter { (f=="همه فایل‌ها" || it.deal==f) && (q.isEmpty() || listOf(it.title,it.address,it.phone).any{x->x.contains(q,true)}) }
        val stats=text("${items.size} فایل",13f,0xFF647C78.toInt(),true); list.addView(stats,LinearLayout.LayoutParams(-1,dp(34)))
        if(items.isEmpty()){ val empty=text("هنوز ملکی ثبت نشده است.\nبرای شروع، گزینه «ثبت ملک» را انتخاب کنید.",15f,0xFF6D8580.toInt()); empty.gravity=Gravity.CENTER; empty.setPadding(dp(20),dp(50),dp(20),dp(50)); list.addView(empty); return }
        items.forEach { p ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(12)); setBackgroundColor(Color.WHITE); elevation=dp(2).toFloat() }
            if (p.photo.isNotBlank() && File(p.photo).exists()) {
                try { val image=ImageView(this).apply { setImageBitmap(android.graphics.BitmapFactory.decodeFile(p.photo)); scaleType=ImageView.ScaleType.CENTER_CROP }
                    card.addView(image, LinearLayout.LayoutParams(-1, dp(150)))
                } catch (_: Exception) { }
            }
            val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            top.addView(text(p.title,17f,DARK,true),LinearLayout.LayoutParams(0,dp(34),1f)); top.addView(text(p.status,11f,TEAL,true)); card.addView(top)
            card.addView(text("${p.deal}  •  ${p.area.ifBlank{"—"}} متر  •  ${p.rooms.ifBlank{"—"}} اتاق",13f,0xFF56716C.toInt()))
            val money=when(p.deal){"فروش"->"قیمت: ${p.price.ifBlank{"—"}}";"رهن کامل"->"رهن: ${p.deposit.ifBlank{"—"}}";else->"رهن: ${p.deposit.ifBlank{"—"}}  |  اجاره: ${p.rent.ifBlank{"—"}}"}
            card.addView(text(money,14f,DARK,true)); if(p.address.isNotBlank()) card.addView(text("📍 ${p.address}",12f,0xFF647C78.toInt()))
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.END; setPadding(0,dp(8),0,0) }
            val edit=TextView(this).apply{text="ویرایش";setTextColor(TEAL);setPadding(dp(12),dp(6),dp(12),dp(6));setOnClickListener{showForm(p)}}
            val del=TextView(this).apply{text="حذف";setTextColor(0xFFB42318.toInt());setPadding(dp(12),dp(6),dp(12),dp(6));setOnClickListener{AlertDialog.Builder(this@MainActivity).setMessage("این ملک حذف شود؟").setNegativeButton("انصراف",null).setPositiveButton("حذف"){_,_->db.delete(p.id);render()}.show()}}
            row.addView(edit);row.addView(del);card.addView(row)
            val lp=LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(12); list.addView(card,lp)
        }
    }
    private fun showForm(old:Property?) {
        val wrap=ScrollView(this); val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),dp(8));layoutDirection=View.LAYOUT_DIRECTION_RTL};wrap.addView(form)
        fun field(label:String,value:String=""):EditText { form.addView(text(label,12f,0xFF56716C.toInt(),true)); val e=EditText(this).apply{setText(value);textSize=14f;singleLine=true;hint=label};form.addView(e,LinearLayout.LayoutParams(-1,dp(48)));return e }
        val title=field("عنوان ملک *",old?.title?:"")
        form.addView(text("نوع معامله",12f,0xFF56716C.toInt(),true)); val deal=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("فروش","رهن کامل","رهن و اجاره","اجاره"));setSelection(listOf("فروش","رهن کامل","رهن و اجاره","اجاره").indexOf(old?.deal).coerceAtLeast(0))};form.addView(deal)
        form.addView(text("وضعیت",12f,0xFF56716C.toInt(),true));val status=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("موجود","فروخته‌شده","اجاره‌داده‌شده"));setSelection(listOf("موجود","فروخته‌شده","اجاره‌داده‌شده").indexOf(old?.status).coerceAtLeast(0))};form.addView(status)
        val price=field("قیمت فروش (تومان)",old?.price?:"");val deposit=field("مبلغ رهن (تومان)",old?.deposit?:"");val rent=field("اجاره ماهانه (تومان)",old?.rent?:"");val area=field("متراژ (متر مربع)",old?.area?:"");val rooms=field("تعداد اتاق",old?.rooms?:"");val address=field("آدرس",old?.address?:"");val phone=field("تلفن مالک",old?.phone?:"");val note=field("توضیحات",old?.note?:"")
        var photo=old?.photo?:"";val photoLabel=text(if(photo.isBlank())"تصویری انتخاب نشده" else "تصویر ثبت‌شده است",12f,TEAL);form.addView(button("انتخاب تصویر ملک"){photoPicker.launch("image/*");photoTarget={path->photo=path;photoLabel.text="تصویر انتخاب شد ✓"}});form.addView(photoLabel)
        AlertDialog.Builder(this).setTitle(if(old==null)"ثبت ملک جدید" else "ویرایش ملک").setView(wrap).setNegativeButton("انصراف",null).setPositiveButton("ذخیره",null).create().also { dlg -> dlg.setOnShowListener { dlg.getButton(-1).setOnClickListener { if(title.text.isBlank()){title.error="عنوان ملک الزامی است";return@setOnClickListener};db.save(Property(old?.id?:0,title.text.toString(),deal.selectedItem.toString(),status.selectedItem.toString(),price.text.toString(),deposit.text.toString(),rent.text.toString(),area.text.toString(),rooms.text.toString(),address.text.toString(),phone.text.toString(),note.text.toString(),photo));dlg.dismiss();render() } };dlg.show() }
    }
    private fun copyPhoto(uri:Uri):String { return try { val dir=File(filesDir,"photos").apply{mkdirs()};val f=File(dir,"${System.currentTimeMillis()}.jpg");contentResolver.openInputStream(uri)!!.use{input->f.outputStream().use{input.copyTo(it)}};f.absolutePath }catch(e:Exception){""} }
    private fun exportBackup(uri:Uri) { try { val temp=File(cacheDir,"amlak-backup.zip");ZipOutputStream(temp.outputStream()).use{z->val dbFile=getDatabasePath("amlak.db");if(dbFile.exists()) addZip(z,dbFile,"amlak.db");val photos=File(filesDir,"photos");photos.listFiles()?.forEach{addZip(z,it,"photos/${it.name}")}};contentResolver.openOutputStream(uri)!!.use{temp.inputStream().copyTo(it)};Toast.makeText(this,"نسخه پشتیبان ذخیره شد",Toast.LENGTH_LONG).show() }catch(e:Exception){Toast.makeText(this,"خطا در پشتیبان‌گیری: ${e.message}",Toast.LENGTH_LONG).show()} }
    private fun addZip(z:ZipOutputStream,f:File,name:String){z.putNextEntry(ZipEntry(name));f.inputStream().use{it.copyTo(z)};z.closeEntry()}
    private fun importBackup(uri:Uri) { AlertDialog.Builder(this).setMessage("اطلاعات فعلی با نسخه پشتیبان جایگزین می‌شود. ادامه می‌دهید؟").setNegativeButton("انصراف",null).setPositiveButton("بازیابی"){_,_->try{db.close();val temp=File(cacheDir,"restore.zip");contentResolver.openInputStream(uri)!!.use{input->temp.outputStream().use{input.copyTo(it)}};ZipInputStream(temp.inputStream()).use{z->var e=z.nextEntry;while(e!=null){val out=if(e.name=="amlak.db")getDatabasePath("amlak.db") else if(e.name.startsWith("photos/"))File(filesDir,e.name) else null;if(out!=null){out.parentFile?.mkdirs();out.outputStream().use{z.copyTo(it)}};z.closeEntry();e=z.nextEntry}};db=Db(this);render();Toast.makeText(this,"بازیابی انجام شد",Toast.LENGTH_LONG).show()}catch(e:Exception){db=Db(this);Toast.makeText(this,"خطا در بازیابی: ${e.message}",Toast.LENGTH_LONG).show()}}.show() }
}
