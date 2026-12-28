package de.robv.android.xposed;
public final class XSharedPreferences {
  public XSharedPreferences(String pkg, String name) {}
  public synchronized boolean hasFileChanged() { return false; }
  public synchronized void reload() {}
  public int getInt(String k, int d) { return d; }
}
