package kr.ac.chungbuk.closet.ui;

import android.content.Context;
import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.BuildConfig;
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
}
