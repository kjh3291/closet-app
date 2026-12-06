package kr.ac.chungbuk.closet.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import kr.ac.chungbuk.closet.BuildConfig;
import kr.ac.chungbuk.closet.MainActivity;
import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.collect.CollectionUpload;
import kr.ac.chungbuk.closet.home.HomeActivity;
import kr.ac.chungbuk.closet.home.PointCooldown;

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
     * server data was reset). Waiting or retrying cannot fix that, so drop the token and every pending
     * request (see {@link #forgetAccount}) and start again from the setup screen, which signs up a new
     * anonymous account.
     *
     * @return true when the screen was closed and the caller should stop handling the error
     */
    public static boolean restartIfUnauthorized(Activity activity, Exception error) {
        if (!ErrorText.isUnauthorized(error)) {
            return false;
        }
        forgetAccount(storage(activity));
        Toast.makeText(activity, "계정 정보를 찾지 못해 시작 설정부터 다시 시작해요", Toast.LENGTH_LONG).show();
        activity.startActivity(MainActivity.intent(activity, MainActivity.SCREEN_SETUP));
        activity.finish();
        return true;
    }

    /**
     * Drops the token and the requests that belong to the old account: A12·A14 request ids and the
     * unfinished A6 collection. A new account collects again, because resending the old A6 after
     * 10 minutes would only fail with 400 STALE_PACKET.
     */
    public static boolean forgetAccount(SharedPreferences storage) {
        return storage.edit()
                .remove("token")
                .remove(PendingRequestId.REDEMPTION)
                .remove(PendingRequestId.CUSTOM_REQUEST)
                .remove(CollectionUpload.PENDING)
                .commit();
    }

    /**
     * U10 [로그아웃]: there is no logout API, so this only forgets the account on this phone. Unlike
     * {@link #forgetAccount} it also drops the body band, styles and today's feedback, so the next
     * screen is a fresh setup, plus the per-sensor point cooldowns and the in-memory tab cache. The
     * background choice ({@code closet-ui}) and the lab sender id ({@code closet-lab}) belong to the
     * phone, not the account, and stay.
     *
     * @return false when the storage could not be written; the caller stays on the screen
     */
    public static boolean logout(Context context) {
        boolean cleared = clearAccount(storage(context));
        cleared &= PointCooldown.clear(context);
        ScreenCache.clear();
        HomeActivity.noticeOnOpen(null);
        return cleared;
    }

    /**
     * Start of a 학번 login or sign-up: only the new token is left, so nothing of an earlier account
     * (setup, pending requests, feedback day) carries over and step 2 asks for the setup again.
     */
    public static boolean startAccount(SharedPreferences storage, String token) {
        return storage.edit().clear().putString("token", token).commit();
    }

    /** Every key in the per-server account storage: token, setup, pending requests, feedback day. */
    public static boolean clearAccount(SharedPreferences storage) {
        return storage.edit().clear().commit();
    }
}
