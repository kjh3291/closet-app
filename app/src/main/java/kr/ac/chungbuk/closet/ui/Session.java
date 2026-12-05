package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import kr.ac.chungbuk.closet.BuildConfig;
import kr.ac.chungbuk.closet.MainActivity;
import kr.ac.chungbuk.closet.api.ClosetApi;

/** Same storage and token as MainActivity: one SharedPreferences file per API server. */
public final class Session {
    public static final String MOCK_URL = "http://10.0.2.2:4010";

    private Session() {}

    public static SharedPreferences storage(Context context) {
        return context.getSharedPreferences(
                "closet-" + Integer.toHexString(BuildConfig.API_URL.hashCode()), Context.MODE_PRIVATE);
    }

    public static String token(Context context) {
        return storage(context).getString("token", "");
    }

    public static ClosetApi api() {
        return new ClosetApi(BuildConfig.API_URL);
    }

    /** Debug build talking to the Prism mock server on the emulator host. */
    public static boolean isMockServer() {
        return BuildConfig.DEBUG && BuildConfig.API_URL.equals(MOCK_URL);
    }

    /**
     * A 401 means the stored token no longer matches an account on this server (for example after the
     * server data was reset). Waiting or retrying cannot fix that, so drop the token and the pending
     * A12·A14 request ids and start again from the setup screen, which signs up a new anonymous account.
     *
     * @return true when the screen was closed and the caller should stop handling the error
     */
    public static boolean restartIfUnauthorized(Activity activity, Exception error) {
        if (!ErrorText.isUnauthorized(error)) {
            return false;
        }
        storage(activity).edit()
                .remove("token")
                .remove(PendingRequestId.REDEMPTION)
                .remove(PendingRequestId.CUSTOM_REQUEST)
                .commit();
        Toast.makeText(activity, "계정 정보를 찾지 못해 시작 설정부터 다시 시작해요", Toast.LENGTH_LONG).show();
        activity.startActivity(MainActivity.intent(activity, MainActivity.SCREEN_SETUP));
        activity.finish();
        return true;
    }
}
