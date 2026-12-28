package de.robv.android.xposed;
import de.robv.android.xposed.callbacks.XCallback;
public abstract class XC_MethodHook extends XCallback {
  protected void beforeHookedMethod(MethodHookParam p) throws Throwable {}
  protected void afterHookedMethod(MethodHookParam p) throws Throwable {}
  public static final class MethodHookParam extends XCallback.Param {
    public java.lang.reflect.Member method; public Object thisObject; public Object[] args;
    public Object getResult() { return null; }
    public void setResult(Object r) {}
  }
  public class Unhook {}
}
