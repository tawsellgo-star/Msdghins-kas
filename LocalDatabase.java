package com.khidmati.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class LocalDatabase extends SQLiteOpenHelper {
    private static final String DB_NAME = "khidmati.db";
    private static final int DB_VERSION = 1;

    public LocalDatabase(Context context) { super(context, DB_NAME, null, DB_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                "email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, " +
                "role TEXT NOT NULL CHECK(role IN ('customer','technician','admin')), " +
                "active INTEGER NOT NULL DEFAULT 1)");
        db.execSQL("CREATE TABLE requests (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, customer_id INTEGER NOT NULL, " +
                "technician_id INTEGER, title TEXT NOT NULL, details TEXT NOT NULL, " +
                "state TEXT NOT NULL DEFAULT 'new', created_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE services (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, description TEXT NOT NULL)");
        db.execSQL("INSERT INTO services(name,description) VALUES " +
                "('السباكة','إصلاح تسربات المياه والأعطال الصحية')," +
                "('الكهرباء','صيانة الأعطال الكهربائية المنزلية')," +
                "('التكييف','تنظيف وصيانة أجهزة التكييف')," +
                "('النجارة','إصلاح الأبواب والأثاث')");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Preserve existing user data; add explicit migrations here when schema changes.
    }

    private String hash(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for (byte b : bytes) out.append(String.format("%02x", b));
            return out.toString();
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    public long register(String name, String email, String password, String role) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("name", name); v.put("email", email.toLowerCase()); v.put("password_hash", hash(password)); v.put("role", role);
        try { return db.insertOrThrow("users", null, v); }
        catch (android.database.SQLException e) { return -1; }
    }

    public Cursor login(String email, String password) {
        Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT id,name,email,role,active FROM users WHERE email=? AND password_hash=? AND active=1 LIMIT 1",
                new String[]{email.toLowerCase(), hash(password)});
        if (!cursor.moveToFirst()) { cursor.close(); return null; }
        return cursor;
    }

    public boolean createRequest(long userId, String title, String details) {
        ContentValues v = new ContentValues();
        v.put("customer_id", userId); v.put("title", title); v.put("details", details);
        v.put("state", "new"); v.put("created_at", System.currentTimeMillis());
        return getWritableDatabase().insert("requests", null, v) != -1;
    }

    public Cursor getRequests(String role, long userId) {
        if ("admin".equals(role))
            return getReadableDatabase().rawQuery("SELECT id,title,details,state FROM requests ORDER BY created_at DESC", null);
        if ("customer".equals(role))
            return getReadableDatabase().rawQuery("SELECT id,title,details,state FROM requests WHERE customer_id=? ORDER BY created_at DESC", new String[]{String.valueOf(userId)});
        return getReadableDatabase().rawQuery("SELECT id,title,details,state FROM requests WHERE state IN ('new','accepted','in_progress') ORDER BY created_at DESC", null);
    }

    public boolean updateRequest(long requestId, long technicianId, String state) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT state,technician_id FROM requests WHERE id=?", new String[]{String.valueOf(requestId)});
            if (!c.moveToFirst()) { c.close(); return false; }
            String oldState = c.getString(0);
            long assigned = c.isNull(1) ? -1 : c.getLong(1);
            c.close();
            ContentValues v = new ContentValues();
            if ("accepted".equals(state)) {
                if (!"new".equals(oldState) || (assigned != -1 && assigned != technicianId)) return false;
                v.put("technician_id", technicianId);
            } else if (assigned != technicianId) return false;
            v.put("state", state);
            int changed = db.update("requests", v, "id=? AND (technician_id=? OR technician_id IS NULL)",
                    new String[]{String.valueOf(requestId), String.valueOf(technicianId)});
            if (changed == 1) { db.setTransactionSuccessful(); return true; }
            return false;
        } finally { db.endTransaction(); }
    }

    public Cursor getServices() {
        return getReadableDatabase().rawQuery("SELECT id,name,description FROM services ORDER BY name", null);
    }
    public Cursor getUsers() {
        return getReadableDatabase().rawQuery("SELECT id,name,email,role,active FROM users ORDER BY id DESC", null);
    }
    public void setUserActive(long id, boolean active) {
        ContentValues v = new ContentValues(); v.put("active", active ? 1 : 0);
        getWritableDatabase().update("users", v, "id=? AND role!='admin'", new String[]{String.valueOf(id)});
    }
}
