package local.pixelagent.codexqa200;
import android.content.Context;
// QA never calls su for lifecycle tests or stops the user's applications.
final class PhonePower {
    static volatile int wakes,stops;
    static boolean linked(Context c){return true;}
    static boolean wake(Context c){wakes++;return true;}
    static void release(Context c){}
    static boolean stop(Context c){stops++;return false;}
}
