package kr.ac.chungbuk.closet;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ble.BleScanner;
import kr.ac.chungbuk.closet.ble.FixturePacket;
import kr.ac.chungbuk.closet.ble.LabUpload;
import kr.ac.chungbuk.closet.ble.PacketSelection;
import kr.ac.chungbuk.closet.ble.SensorIntegration;
import kr.ac.chungbuk.closet.ble.SensorPacket;
import kr.ac.chungbuk.closet.collect.CollectResult;
import kr.ac.chungbuk.closet.collect.CollectResultActivity;
import kr.ac.chungbuk.closet.collect.CollectionUpload;
import kr.ac.chungbuk.closet.home.HomeActivity;
import kr.ac.chungbuk.closet.home.MapSensors;
import kr.ac.chungbuk.closet.home.PersonalPlaces;
import kr.ac.chungbuk.closet.home.SensorMapView;
import kr.ac.chungbuk.closet.onboarding.ProfileInput;
import kr.ac.chungbuk.closet.onboarding.ProfileInput.Style;
import kr.ac.chungbuk.closet.onboarding.SetupForm;
import kr.ac.chungbuk.closet.onboarding.StartRoute;
import kr.ac.chungbuk.closet.onboarding.StudentId;
import kr.ac.chungbuk.closet.ui.Palette;
import kr.ac.chungbuk.closet.ui.ScreenCache;
import kr.ac.chungbuk.closet.ui.ScreenFrame;
import kr.ac.chungbuk.closet.ui.Session;
import kr.ac.chungbuk.closet.ui.Sheet;
import kr.ac.chungbuk.closet.ui.Ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    /** Which screen to open: U1 setup, U10 settings or U4 collect. Without it, saved users go home. */
    public static final String EXTRA_SCREEN = "kr.ac.chungbuk.closet.SCREEN";
    public static final String SCREEN_SETUP = "setup";
    public static final String SCREEN_SETTINGS = "settings";
    public static final String SCREEN_COLLECT = "collect";
    private static final String EXTRA_TARGET_SENSOR = "kr.ac.chungbuk.closet.TARGET_SENSOR";
    private static final String EXTRA_RETRY_COLLECTION = "kr.ac.chungbuk.closet.RETRY_COLLECTION";
    /** Set only by our own logout; the text is fixed here so another app opening this screen cannot inject one. */
    private static final String EXTRA_LOGGED_OUT = "kr.ac.chungbuk.closet.LOGGED_OUT";
    private static final String STATE_START_AFTER_PERMISSION = "start_after_ble_permission";
    /** The 자주 가는 곳 choice (sensor ids only: never the PIN or token), kept over a recreation. */
    private static final String STATE_PLACES_CHOSEN = "places_chosen";
    /** The settings 자주 가는 곳 screen was open (step 3 is reopened by StartRoute itself). */
    private static final String STATE_PLACES_SETTINGS = "places_settings";
    private static final String STATE_PLACES_ENTRY = "places_entry";
    private static final int BLE_PERMISSION_REQUEST = 1;
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();

    private SharedPreferences storage;
    private ClosetApi api;
    private BleScanner scanner;
    private CollectionUpload uploads;
    private ScreenFrame frame;
    private LinearLayout screen;
    private TextView status;
    private Button scanButton;
    private Button demoButton;
    private Button settingsButton;
    private TextView targetSensorLabel;
    private boolean scanning;
    private boolean busy;
    private boolean startAfterPermission;
    private String targetSensorId;
    private boolean retryOnOpen;
    /** A setup button asked for the collection permissions; the user presses it again after granting. */
    private boolean setupAwaitingPermission;
    /** The 자주 가는 곳 screen last shown (current when {@code screen == places.card}). */
    private PlacesScreen places;
    /**
     * API 33+: takes system back while A18 of 자주 가는 곳 runs, so it does nothing (with targetSdk 36,
     * Android 16 sends back here and never calls onBackPressed). Registered only then; null otherwise.
     */
    private OnBackInvokedCallback savingBack;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        storage = getSharedPreferences("closet-" + Integer.toHexString(BuildConfig.API_URL.hashCode()),
                MODE_PRIVATE);
        api = new ClosetApi(BuildConfig.API_URL);
        uploads = new CollectionUpload(storage, api);
        scanner = new BleScanner(this);
        String screen = getIntent().getStringExtra(EXTRA_SCREEN);
        if (SCREEN_SETTINGS.equals(screen)) {
            if (savedInstanceState != null && savedInstanceState.getBoolean(STATE_PLACES_SETTINGS)) {
                showPlaces(false, Entry.RESUMED);
                places.restored = savedInstanceState.getStringArrayList(STATE_PLACES_CHOSEN);
            } else {
                showProfile();
            }
        } else if (SCREEN_COLLECT.equals(screen)) {
            targetSensorId = getIntent().getStringExtra(EXTRA_TARGET_SENSOR);
            retryOnOpen = getIntent().getBooleanExtra(EXTRA_RETRY_COLLECTION, false);
            showCollect("");
            if (savedInstanceState != null) {
                startAfterPermission = savedInstanceState.getBoolean(STATE_START_AFTER_PERMISSION);
            } else if (retryOnOpen) {
                upload(null, null);
            } else if (targetSensorId != null) {
                startCollection();
            }
        } else {
            StartRoute route = StartRoute.of(!storage.getString("token", "").isEmpty(),
                    storage.contains("styles"), SCREEN_SETUP.equals(screen),
                    StartRoute.placesPending(storage.contains(StartRoute.PLACES_DONE),
                            storage.getBoolean(StartRoute.PLACES_DONE, false)));
            if (route == StartRoute.LOGIN) {
                showLogin();
                if (getIntent().getBooleanExtra(EXTRA_LOGGED_OUT, false) && savedInstanceState == null) {
                    ScreenFrame shown = frame;
                    shown.card.post(() -> shown.notice("로그아웃했어요.", 0));
                }
            } else if (route == StartRoute.SETUP) {
                showSetup(Entry.RESUMED);
            } else if (route == StartRoute.PLACES) {
                showPlaces(true, savedEntry(savedInstanceState));
                if (savedInstanceState != null) {
                    places.restored = savedInstanceState.getStringArrayList(STATE_PLACES_CHOSEN);
                }
            } else {
                openHome();
            }
        }
    }

    public static Intent intent(Context context, String screen) {
        return new Intent(context, MainActivity.class).putExtra(EXTRA_SCREEN, screen);
    }

    public static Intent collectSensorIntent(Context context, String sensorId) {
        return intent(context, SCREEN_COLLECT).putExtra(EXTRA_TARGET_SENSOR, sensorId);
    }

    public static Intent retryCollectionIntent(Context context) {
        return intent(context, SCREEN_COLLECT).putExtra(EXTRA_RETRY_COLLECTION, true);
    }

    private void openHome() {
        startActivity(new Intent(this, HomeActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    private void startScreen(String title) {
        startScreen(title, null);
    }

    /** A start step shows "1/3"·"2/3"·"3/3" under its title. */
    private void startScreen(String title, StartRoute step) {
        String progress = step == null ? null : step.progress();
        frame = ScreenFrame.install(this, null, progress == null ? 120 : 150, false);
        LinearLayout hero = Ui.column(this);
        hero.addView(Ui.heroTitle(this, title));
        if (progress != null) {
            TextView sub = Ui.heroSub(this, progress);
            sub.setContentDescription("시작 설정 3단계 중 " + (step.ordinal() + 1) + "단계");
            hero.addView(Ui.top(this, sub, 6));
        }
        frame.heroContent.addView(hero);
        screen = frame.card;
    }

    private TextView text(String value, int size) {
        boolean title = size >= 20;
        TextView view = Ui.text(this, value, title ? size : 15, title ? Palette.INK : Palette.MUTED, title);
        view.setLineSpacing(0, 1.4f);
        screen.addView(Ui.top(this, view, screen.getChildCount() == 0 ? 0 : 20));
        return view;
    }

    private Button button(String label, Runnable action) {
        return addButton(Ui.primary(this, label), action);
    }

    private Button secondaryButton(String label, Runnable action) {
        return addButton(Ui.secondary(this, label), action);
    }

    private Button addButton(Button button, Runnable action) {
        button.setOnClickListener(view -> action.run());
        screen.addView(Ui.top(this, button, 10));
        return button;
    }

    private EditText decimalInput(String label) {
        EditText input = new EditText(this);
        Ui.field(this, input);
        input.setContentDescription(label);
        input.setHint(label);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);
        screen.addView(Ui.top(this, input, 10));
        return input;
    }

    /** Numeric field for the 학번 or its PIN. Not saved with the instance state, never autofilled. */
    private EditText digitsInput(String label, String hint, int length, boolean masked) {
        EditText input = new EditText(this);
        Ui.field(this, input);
        input.setContentDescription(label);
        input.setHint(hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | (masked ? InputType.TYPE_NUMBER_VARIATION_PASSWORD : 0));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);
        screen.addView(Ui.top(this, input, 10));
        return input;
    }

    private static void setEnabled(boolean enabled, Button... buttons) {
        for (Button button : buttons) {
            if (button != null) {
                button.setEnabled(enabled);
            }
        }
    }

    /** U10 settings. Start uses {@link #showLogin} then {@link #showSetup}. */
    private void showProfile() {
        startScreen("설정");
        text("주변 센서를 찾으려면 블루투스와 정확한 위치 권한이 필요해요.", 16);
        secondaryButton("수집 권한 확인", this::requestBlePermissions);
        EditText[] account = new EditText[2];
        addStudentFields(account);
        EditText studentId = account[0];
        EditText pin = account[1];
        text(PRIVACY, 16);
        ProfileInput.BmiBand[] savedBand = {loadBmiBand()};
        String[] registeredStudentId = {null};
        TextView current = text("현재 체형 구간과 보정값을 확인하는 중…", 16);
        text("스타일만 바꾸려면 키와 체중을 비워 두세요.", 16);
        EditText height = decimalInput("키 (cm)");
        EditText weight = decimalInput("체중 (kg)");
        List<Style> selected = addStylePicker();
        status = text("", 16);
        Button save = button("저장", () -> {});
        Button back = secondaryButton("돌아가기", () -> {
            if (SCREEN_SETTINGS.equals(getIntent().getStringExtra(EXTRA_SCREEN))) {
                finish();
            } else {
                showCollect("");
            }
        });
        secondaryButton("자주 가는 곳", () -> showPlaces(false, Entry.RESUMED));
        Button logout = secondaryButton("로그아웃", () -> confirmLogout(registeredStudentId[0]));
        save.setOnClickListener(view -> {
            try {
                if (selected.isEmpty()) {
                    status.setText(SetupForm.STYLE_MESSAGE);
                    return;
                }
                // Both empty keeps the current registration. A 학번 always goes with its PIN.
                String registerStudentId = StudentId.normalize(studentId.getText().toString());
                String registerPin = pin.getText().toString();
                String studentError = StudentId.saveError(registerStudentId, registerPin, false);
                if (studentError != null) {
                    status.setText(studentError);
                    return;
                }
                ProfileInput.BmiBand band = savedBand[0];
                String heightValue = height.getText().toString();
                String weightValue = weight.getText().toString();
                if (band == null || !heightValue.isEmpty() || !weightValue.isEmpty()) {
                    band = ProfileInput.bmiBand(Double.parseDouble(heightValue), Double.parseDouble(weightValue));
                }
                JSONObject request = profileRequest(band, selected);
                setEnabled(false, save, back, logout);
                status.setText("저장하는 중…");
                persistProfile(request, registerStudentId, registerPin, save, back, logout);
            } catch (IllegalArgumentException e) {
                status.setText(SetupForm.HEIGHT_WEIGHT_MESSAGE);
            } catch (JSONException e) {
                status.setText("입력값을 저장할 수 없어요.");
            }
        });
        save.setEnabled(false);
        loadProfileSummary(current, savedBand, registeredStudentId, save, screen);
    }

    /** How the user reached the start setup, for the notice on home. Kept in memory only. */
    private enum Entry { JOINED, LOGGED_IN, RESUMED }

    /** Setup and settings: what the server keeps and what it works out (spec v2.1 §5). */
    private static final String PRIVACY =
            "서버에는 체형 구간, 학번, 암호화한 PIN, 자주 가는 곳이 저장되고, 수집 기록으로 자주 가는 곳을 추정해요";

    private static String entryNotice(Entry entry) {
        return entry == Entry.JOINED ? "가입했어요."
                : entry == Entry.LOGGED_IN ? "학번으로 로그인했어요." : "설정을 저장했어요.";
    }

    /**
     * Start step 1 (no token): 학번·PIN, then [로그인] (A17) or [가입하기] (A1 → A16). Both go on to
     * {@link #showSetup}; nothing is stored as set up until its [저장] succeeds.
     */
    private void showLogin() {
        startScreen("로그인", StartRoute.LOGIN);
        text("학번과 PIN을 입력해 주세요.", 16);
        EditText studentId = digitsInput("학번", "학번 (10자리)", 10, false);
        EditText pin = digitsInput("PIN", "PIN 4자리", 4, true);
        text("처음이면 [가입하기]를 눌러 주세요.", 16);
        Button login = button("로그인", () -> {});
        Button join = secondaryButton("가입하기", () -> {});
        status = text("", 16);
        login.setOnClickListener(view -> enter(studentId, pin, false, login, join));
        join.setOnClickListener(view -> enter(studentId, pin, true, login, join));
    }

    private void enter(EditText studentIdField, EditText pinField, boolean join, Button... controls) {
        String studentId = StudentId.normalize(studentIdField.getText().toString());
        String pin = pinField.getText().toString();
        String error = StudentId.saveError(studentId, pin, true);
        if (error != null) {
            status.setText(error);
            return;
        }
        setEnabled(false, controls);
        if (join) {
            status.setText("가입하는 중…");
            join(studentId, pin, controls);
        } else {
            status.setText("로그인하는 중…");
            studentLogin(studentId, pin, controls);
        }
    }

    /**
     * Start step 2 (a token, no setup stored): the original setup without 학번·PIN. 키·체중, a style
     * and the collection permissions are all required (SetupForm), then [저장] sends A2.
     */
    private void showSetup(Entry entry) {
        startScreen("시작 설정", StartRoute.SETUP);
        text("주변 센서를 찾으려면 블루투스와 정확한 위치 권한이 필요해요.", 16);
        secondaryButton("수집 권한 확인", this::requestBlePermissions);
        text(PRIVACY, 16);
        EditText height = decimalInput("키 (cm)");
        EditText weight = decimalInput("체중 (kg)");
        List<Style> selected = addStylePicker();
        status = text("", 16);
        Button save = button("저장", () -> {});
        save.setOnClickListener(view -> {
            SetupForm form = SetupForm.check(height.getText().toString(), weight.getText().toString(),
                    selected.size(), hasBlePermissions());
            if (form.error != null) {
                status.setText(form.error);
                if (SetupForm.PERMISSION_MESSAGE.equals(form.error)) {
                    setupAwaitingPermission = true;
                    requestPermissions(blePermissions(), BLE_PERMISSION_REQUEST);
                }
                return;
            }
            JSONObject request;
            try {
                request = profileRequest(form.band, selected);
            } catch (JSONException e) {
                status.setText("입력값을 저장할 수 없어요.");
                return;
            }
            save.setEnabled(false);
            status.setText("저장하는 중…");
            saveSetup(request, entry, save);
        });
    }

    /**
     * A2 with the start setup, then step 3. places_done is stored false first, so a restart before step 3
     * is left opens it again. A 401 means the new token is already gone: back to step 1.
     */
    private void saveSetup(JSONObject request, Entry entry, Button save) {
        NETWORK.execute(() -> {
            try {
                api.updateProfile(storage.getString("token", ""), request);
                storage.edit().putBoolean(StartRoute.PLACES_DONE, false).commit();
                storeSetup(request);
                onScreen(() -> showPlaces(true, entry));
            } catch (IOException | JSONException e) {
                onScreen(() -> {
                    if (!Session.restartIfUnauthorized(this, e)) {
                        status.setText(messageFor(e));
                        save.setEnabled(true);
                    }
                });
            }
        });
    }

    /** Views of the 자주 가는 곳 screen, filled once A3 and A5 arrived. */
    private static final class PlacesScreen {
        LinearLayout card;
        SensorMapView map;
        TextView line;
        LinearLayout chips;
        Button done;
        Button retry;
        /** [건너뛰기]·[이전] or [돌아가기], disabled while A18 runs. */
        final List<Button> leave = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        /** A3 favorite_sensor_ids as read; the ones not on the map are kept when saving. */
        List<String> stored = new ArrayList<>();
        /** The stored places chosen when the map arrived: [완료] with all of them taken off clears them. */
        List<String> preselected = new ArrayList<>();
        boolean onboarding;
        Entry entry;
        /** The choice before a recreation; put on the map over the preselection when A5 arrives. */
        ArrayList<String> restored;
        /** A3 and A5 arrived and the map holds the choice. */
        boolean loaded;
        /** A18 is running: the buttons are disabled and system back is ignored. */
        boolean saving;
    }

    /**
     * Start step 3 ({@code onboarding}) or U10 "자주 가는 곳": the A5 sensors without test sensors on the
     * map, no user location (so no collection circle), a tap chooses or un-chooses a marker and the chips
     * below remove one. Step 3 [완료] sends A18 and goes home whatever A18 answers; [건너뛰기] goes home;
     * [이전] goes back to step 2. In settings [저장] sends A18 (an empty list clears) and stays on errors.
     */
    private void showPlaces(boolean onboarding, Entry entry) {
        startScreen("자주 가는 곳", onboarding ? StartRoute.PLACES : null);
        text(PersonalPlaces.GUIDE, 16);
        text("지도에서 센서를 누르면 고르고, 다시 누르면 빠져요.", 16);
        PlacesScreen view = new PlacesScreen();
        view.card = screen;
        view.onboarding = onboarding;
        view.entry = entry;
        places = view;
        view.map = new SensorMapView(this);
        view.map.setMultiSelect(ids -> renderChosen(view, ids));
        screen.addView(view.map, Ui.lp(Ui.MATCH, Ui.dp(this, 280)));
        Ui.top(this, view.map, 12);
        view.line = text("", 16);
        view.line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        view.chips = Ui.row(this);
        chipScroll.addView(view.chips);
        screen.addView(Ui.top(this, chipScroll, 8));
        status = text("지도를 불러오는 중…", 16);
        view.done = button(onboarding ? "완료" : "저장", () -> savePlaces(view, onboarding, entry));
        view.done.setEnabled(false);
        view.retry = secondaryButton("다시 불러오기", () -> loadPlaces(view, onboarding, entry));
        view.retry.setVisibility(View.GONE);
        if (onboarding) {
            view.leave.add(secondaryButton("건너뛰기", () -> finishStart(entryNotice(entry))));
            view.leave.add(secondaryButton("이전", () -> showSetup(entry)));
        } else {
            view.leave.add(secondaryButton("돌아가기", this::showProfile));
        }
        renderChosen(view, new ArrayList<>());
        loadPlaces(view, onboarding, entry);
    }

    /** "고른 곳: 4번 · 7번" and one chip with × per chosen sensor. */
    private void renderChosen(PlacesScreen view, List<String> ids) {
        view.line.setText(PersonalPlaces.chosenLine(ids, view.names));
        view.chips.removeAllViews();
        for (String id : ids) {
            String name = PersonalPlaces.nameOf(id, view.names);
            TextView chip = Ui.chip(this, name + "  ×", Palette.RED, Palette.RED_TINT);
            chip.setMinHeight(Ui.dp(this, 36));
            chip.setContentDescription(name + " 빼기");
            chip.setOnClickListener(tapped -> {
                List<String> left = view.map.chosen();
                left.remove(id);
                view.map.setChosen(left);
                renderChosen(view, left);
            });
            LinearLayout.LayoutParams params = Ui.lp(Ui.WRAP, Ui.WRAP);
            params.setMarginEnd(Ui.dp(this, 6));
            view.chips.addView(chip, params);
        }
    }

    /**
     * A3 then A5. A3 without favorite_sensor_ids is a server that cannot store places (older or rolled
     * back): step 3 is left for home at once, settings say so. The stored places that are on the map now
     * are chosen to begin with.
     */
    private void loadPlaces(PlacesScreen view, boolean onboarding, Entry entry) {
        view.retry.setVisibility(View.GONE);
        view.done.setEnabled(false);
        status.setText("지도를 불러오는 중…");
        NETWORK.execute(() -> {
            try {
                String token = storage.getString("token", "");
                List<String> stored = ClosetApi.favoriteSensorIds(api.getProfile(token));
                if (StartRoute.afterSetup(stored != null) == StartRoute.HOME) {
                    onScreen(() -> {
                        if (screen != view.card) {
                            return;
                        }
                        if (onboarding) {
                            finishStart(entryNotice(entry));
                        } else {
                            status.setText("지금 서버에서는 자주 가는 곳을 고를 수 없어요.");
                        }
                    });
                    return;
                }
                List<SensorMapView.Sensor> sensors = MapSensors.parse(api.getMap(token), Instant.now(), true);
                onScreen(() -> {
                    if (screen != view.card) {
                        return;
                    }
                    view.names = PersonalPlaces.names(sensors);
                    view.map.setSensors(sensors, null, null);
                    view.stored = stored;
                    view.preselected = PersonalPlaces.preselect(stored, view.names.keySet());
                    List<String> chosen = PersonalPlaces.firstChoice(view.restored, view.preselected,
                            view.names.keySet());
                    view.restored = null;
                    view.loaded = true;
                    view.map.setChosen(chosen);
                    renderChosen(view, chosen);
                    status.setText(sensors.isEmpty() ? "지금은 고를 수 있는 센서가 없어요." : "");
                    // No sensors: nothing can be chosen, and [저장] would send only what was stored or [].
                    view.done.setEnabled(!sensors.isEmpty());
                });
            } catch (IOException | JSONException e) {
                onScreen(() -> {
                    if (screen != view.card || Session.restartIfUnauthorized(this, e)) {
                        return;
                    }
                    status.setText(messageFor(e));
                    view.retry.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    /**
     * A18 with the chosen sensors and the stored ones that were not on the map. Step 3: nothing chosen
     * when nothing was chosen to begin with is the same as [건너뛰기] (taking stored places off does send
     * A18), and a failure of any kind (a server without A18 answers 404) still goes home, saying the places
     * can be chosen later. Settings: the home cache is dropped so the next recommendation uses the new places.
     */
    private void savePlaces(PlacesScreen view, boolean onboarding, Entry entry) {
        List<String> chosen = view.map.chosen();
        if (onboarding && !PersonalPlaces.sendsOnDone(chosen, view.preselected)) {
            finishStart(entryNotice(entry));
            return;
        }
        List<String> ids = PersonalPlaces.toSend(chosen, view.stored, view.names.keySet());
        setSaving(view, true);
        view.done.setEnabled(false);
        for (Button button : view.leave) {
            button.setEnabled(false);
        }
        status.setText("저장하는 중…");
        NETWORK.execute(() -> {
            try {
                api.updateFavoritePlaces(storage.getString("token", ""), ids);
                // Here, not in onScreen: that is skipped when the screen is already closing (back pressed).
                ScreenCache.clear();
                onScreen(() -> {
                    setSaving(view, false);
                    if (onboarding) {
                        finishStart("자주 가는 곳을 저장했어요.");
                    } else {
                        HomeActivity.noticeOnOpen("자주 가는 곳을 저장했어요.");
                        openHome();
                    }
                });
            } catch (IOException | JSONException e) {
                onScreen(() -> {
                    setSaving(view, false);
                    if (onboarding) {
                        finishStart(PersonalPlaces.LATER);
                    } else if (screen == view.card && !Session.restartIfUnauthorized(this, e)) {
                        status.setText(messageFor(e));
                        view.done.setEnabled(true);
                        for (Button button : view.leave) {
                            button.setEnabled(true);
                        }
                    }
                });
            }
        });
    }

    /**
     * Marks A18 as running or done and, on API 33+, registers or unregisters the back callback that
     * ignores system back meanwhile. Main thread only. When the activity closes before A18 answers
     * (onScreen is then skipped), onDestroy unregisters.
     */
    private void setSaving(PlacesScreen view, boolean saving) {
        view.saving = saving;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (saving && savingBack == null) {
                savingBack = () -> { };
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT, savingBack);
            } else if (!saving) {
                unregisterSavingBack();
            }
        }
    }

    private void unregisterSavingBack() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && savingBack != null) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(savingBack);
            savingBack = null;
        }
    }

    /**
     * Below API 33, and on 33~35 where the manifest does not opt into OnBackInvokedCallback, system back
     * comes here: ignored while A18 of 자주 가는 곳 runs, otherwise the default (other screens unchanged).
     * Android 16+ does not call this (lint GestureBackNavigation): savingBack covers it there.
     */
    @SuppressLint("GestureBackNavigation")
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (places != null && screen == places.card && !PersonalPlaces.backAllowed(places.saving)) {
            return;
        }
        super.onBackPressed();
    }

    /**
     * Leaves step 3 for good (places_done true) and opens home with the notice. apply(), not commit(), on
     * the main thread: the in-memory value changes at once, and home and StartRoute read it from there.
     */
    private void finishStart(String notice) {
        storage.edit().putBoolean(StartRoute.PLACES_DONE, true).apply();
        HomeActivity.noticeOnOpen(notice);
        openHome();
    }

    /** A2 body: {"bmi_band", "styles"} in the chosen order. */
    private static JSONObject profileRequest(ProfileInput.BmiBand band, List<Style> selected) throws JSONException {
        JSONArray styles = new JSONArray();
        for (Style style : selected) {
            styles.put(style.name());
        }
        return new JSONObject().put("bmi_band", band.name()).put("styles", styles);
    }

    /** Stores the setup that A2 accepted; MainActivity opens home once "styles" is stored. */
    private void storeSetup(JSONObject request) throws IOException, JSONException {
        if (!storage.edit().putString("styles", request.getJSONArray("styles").toString())
                .putString("bmi_band", request.getString("bmi_band")).commit()) {
            throw new IOException("Could not persist the completed setup");
        }
    }

    /** The guide line, then 1~3 style buttons in priority order; returns the live selection. */
    private List<Style> addStylePicker() {
        text("선호 스타일을 우선순위대로 1~3개 선택해 주세요.", 16);
        List<Style> selected = loadStyles();
        Button[] styleButtons = new Button[Style.values().length];
        for (Style style : Style.values()) {
            styleButtons[style.ordinal()] = button("", () -> {
                if (selected.contains(style)) {
                    selected.remove(style);
                } else if (selected.size() < 3) {
                    selected.add(style);
                }
                updateStyleLabels(selected, styleButtons);
            });
        }
        updateStyleLabels(selected, styleButtons);
        return selected;
    }

    /** U10 학번 and PIN fields with the line under them; fills {@code fields} with the two inputs. */
    private void addStudentFields(EditText[] fields) {
        fields[0] = digitsInput("학번", "학번 (10자리)", 10, false);
        fields[1] = digitsInput("PIN", "PIN 4자리", 4, true);
        text("학번이나 PIN을 바꾸지 않으려면 둘 다 비워 두세요.", 16);
    }

    /** U10 [로그아웃]: confirm first, warning harder when no 학번 can bring the account back. */
    private void confirmLogout(String registeredStudentId) {
        Sheet.confirm(this, "로그아웃", StudentId.logoutMessage(registeredStudentId), "취소", "로그아웃",
                this::logout).show();
    }

    /**
     * No logout API: forget the account on this phone (Session.logout) and open a fresh setup as the
     * only screen, so back never returns to the old account's home.
     */
    private void logout() {
        if (!Session.logout(this)) {
            status.setText("로그아웃하지 못했어요. 다시 시도해 주세요.");
            return;
        }
        startActivity(intent(this, SCREEN_SETUP).putExtra(EXTRA_LOGGED_OUT, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private ProfileInput.BmiBand loadBmiBand() {
        String saved = storage.getString("bmi_band", "");
        return saved.isEmpty() ? null : ProfileInput.BmiBand.valueOf(saved);
    }

    private void loadProfileSummary(TextView current, ProfileInput.BmiBand[] savedBand,
                                    String[] registeredStudentId, Button save, LinearLayout profileScreen) {
        NETWORK.execute(() -> {
            try {
                JSONObject profile = api.getProfile(storage.getString("token", ""));
                ProfileInput.BmiBand band = profile.isNull("bmi_band") ? null
                        : ProfileInput.BmiBand.valueOf(profile.getString("bmi_band"));
                double bmi = profile.getDouble("bmi_offset_c");
                double feedback = profile.getDouble("feedback_offset_c");
                double request = profile.getDouble("request_offset_c");
                String studentId = profile.isNull("student_id") ? null : profile.getString("student_id");
                onScreen(() -> {
                    if (screen != profileScreen) {
                        return;
                    }
                    savedBand[0] = band;
                    registeredStudentId[0] = studentId;
                    String bmiLabel = band == null ? "미설정" : band.name();
                    String studentLabel = studentId == null ? "학번 미등록" : "학번 " + studentId;
                    current.setText(getString(R.string.profile_summary, bmiLabel, bmi, feedback, request,
                            studentLabel));
                    save.setEnabled(true);
                });
            } catch (IOException | JSONException | IllegalArgumentException e) {
                onScreen(() -> {
                    if (screen == profileScreen && !Session.restartIfUnauthorized(this, e)) {
                        current.setText(messageFor(e));
                        save.setEnabled(true);
                    }
                });
            }
        });
    }

    private List<Style> loadStyles() {
        List<Style> styles = new ArrayList<>();
        try {
            JSONArray stored = new JSONArray(storage.getString("styles", "[]"));
            for (int i = 0; i < stored.length(); i++) {
                styles.add(Style.valueOf(stored.getString(i)));
            }
        } catch (JSONException | IllegalArgumentException ignored) {
            styles.clear();
        }
        return styles;
    }

    private void updateStyleLabels(List<Style> selected, Button[] styleButtons) {
        String[] names = {"캐주얼", "미니멀", "스트리트", "스포티"};
        for (Style style : Style.values()) {
            int rank = selected.indexOf(style) + 1;
            String name = names[style.ordinal()];
            Button button = styleButtons[style.ordinal()];
            button.setText(rank > 0 ? rank + "순위 · " + name : name);
            button.setBackground(Ui.pressable(rank > 0
                    ? Ui.outlined(Palette.RED_TINT, Palette.RED, Ui.dp(this, 2), Ui.dp(this, Ui.R_BUTTON))
                    : Ui.outlined(Palette.SURFACE, Palette.SURFACE, Ui.dp(this, 2), Ui.dp(this, Ui.R_BUTTON))));
            button.setTextColor(rank > 0 ? Palette.RED : Palette.INK);
            button.setEnabled(rank > 0 || selected.size() < 3);
        }
    }

    /** U10 [저장]: A2, then A16 when a student id should be registered. */
    private void persistProfile(JSONObject request, String studentId, String pin, Button... controls) {
        NETWORK.execute(() -> {
            try {
                String token = storage.getString("token", "");
                boolean stored = !token.isEmpty();
                if (!stored) {
                    token = signUp();
                }
                boolean renewed = false;
                try {
                    api.updateProfile(token, request);
                } catch (ClosetApi.ApiFailure e) {
                    if (e.status != 401 || !stored) {
                        throw e;
                    }
                    // The stored account is gone from the server. The user is already on this screen, so
                    // save the same input under a new anonymous account (once) instead of reopening it.
                    if (!Session.forgetAccount(storage)) {
                        throw new IOException("Could not drop the old session");
                    }
                    token = signUp();
                    api.updateProfile(token, request);
                    renewed = true;
                }
                String studentError = studentId == null ? null : registerStudentId(token, studentId, pin, true);
                storeSetup(request);
                if (studentError != null) {
                    onScreen(() -> {
                        status.setText(studentError);
                        setEnabled(true, controls);
                    });
                    return;
                }
                String notice = renewed ? "계정을 새로 만들어 설정을 저장했어요." : "설정을 저장했어요.";
                onScreen(() -> {
                    HomeActivity.noticeOnOpen(notice);
                    openHome();
                });
            } catch (IOException | JSONException e) {
                onScreen(() -> {
                    status.setText(messageFor(e));
                    setEnabled(true, controls);
                });
            }
        });
    }

    /** A16. Returns the message to show for a rejected student id, or null when it was registered. */
    private String registerStudentId(String token, String studentId, String pin, boolean editing)
            throws IOException, JSONException {
        try {
            api.updateStudentId(token, studentId, pin);
            return null;
        } catch (ClosetApi.ApiFailure e) {
            if ("STUDENT_ID_TAKEN".equals(e.code) || e.status == 409) {
                return editing ? "이미 다른 계정에 등록된 학번이에요."
                        : "이미 가입한 학번이에요. [로그인]을 눌러 주세요.";
            }
            if (e.status == 400) {
                return "학번은 숫자 10자리, PIN은 숫자 4자리로 적어 주세요.";
            }
            throw e;
        }
    }

    /**
     * A17: log in to the account that registered this student id. The token starts a clean account
     * state (Session.startAccount), then step 2 asks for the setup again. A 401 from A17 is a wrong
     * 학번 or PIN, so it is shown here and never goes through Session.restartIfUnauthorized.
     */
    private void studentLogin(String studentId, String pin, Button... controls) {
        NETWORK.execute(() -> {
            try {
                String token = api.studentLogin(studentId, pin).getString("token");
                if (token.isEmpty() || !Session.startAccount(storage, token)) {
                    throw new IOException("Could not persist the student session");
                }
                onScreen(() -> showSetup(Entry.LOGGED_IN));
            } catch (IOException | JSONException e) {
                onScreen(() -> {
                    status.setText(studentLoginMessage(e));
                    setEnabled(true, controls);
                });
            }
        });
    }

    /**
     * [가입하기]: A1 then A16 with the 학번·PIN. If A16 does not succeed the new token is dropped here,
     * so a retry or a [로그인] never keeps using that account (it stays on the server, without a 학번).
     */
    private void join(String studentId, String pin, Button... controls) {
        NETWORK.execute(() -> {
            String message;
            try {
                String token = api.createUser().getString("token");
                if (token.isEmpty() || !Session.startAccount(storage, token)) {
                    throw new IOException("Could not persist the anonymous session");
                }
                message = registerStudentId(token, studentId, pin, false);
                if (message == null) {
                    onScreen(() -> showSetup(Entry.JOINED));
                    return;
                }
            } catch (IOException | JSONException e) {
                message = messageFor(e);
            }
            Session.forgetAccount(storage);
            String shown = message;
            onScreen(() -> {
                status.setText(shown);
                setEnabled(true, controls);
            });
        });
    }

    private String studentLoginMessage(Exception e) {
        if (e instanceof ClosetApi.ApiFailure) {
            ClosetApi.ApiFailure failure = (ClosetApi.ApiFailure) e;
            if (failure.status == 401) {
                return "학번 또는 PIN이 맞지 않아요.";
            }
            if (failure.status == 429 || "LOGIN_LOCKED".equals(failure.code)) {
                return "PIN을 여러 번 틀려서 10분 동안 로그인할 수 없어요.";
            }
            if (failure.status == 400) {
                return "학번은 숫자 10자리, PIN은 숫자 4자리로 적어 주세요.";
            }
        }
        return messageFor(e);
    }

    /** A1: a new anonymous account. The token is committed before it is used. */
    private String signUp() throws IOException, JSONException {
        String token = api.createUser().getString("token");
        if (token.isEmpty() || !storage.edit().putString("token", token).commit()) {
            throw new IOException("Could not persist the anonymous session");
        }
        return token;
    }

    private void showCollect(String message) {
        startScreen("센서 수집");
        targetSensorLabel = targetSensorId == null ? null : text("수집할 센서 · " + targetSensorId, 16);
        status = text(message, 16);
        scanButton = button("수집하기", this::collectOrRetry);
        demoButton = null;
        if (!retryOnOpen && Session.isMockServer()) {
            demoButton = secondaryButton("테스트 센서로 수집", this::collectFixture);
        }
        settingsButton = secondaryButton("설정", this::showProfile);
        if (targetSensorId != null || retryOnOpen) {
            // Opened from the map to collect: settings live under the home gear, not here.
            settingsButton.setVisibility(View.GONE);
        }
        updateCollectButtons();
    }

    private void updateCollectButtons() {
        boolean pending = uploads.hasPending();
        scanButton.setText(pending || retryOnOpen ? "업로드 다시 시도" : "수집하기");
        scanButton.setEnabled(!scanning && !busy && (pending || !retryOnOpen));
        if (targetSensorLabel != null) {
            targetSensorLabel.setVisibility(pending ? View.GONE : View.VISIBLE);
        }
        settingsButton.setEnabled(!scanning && !busy);
        if (demoButton != null) {
            demoButton.setEnabled(!pending && !scanning && !busy);
        }
    }

    private void collectOrRetry() {
        if (uploads.hasPending()) {
            upload(null, null);
        } else {
            startCollection();
        }
    }

    private void startCollection() {
        if (uploads.hasPending()) {
            showPendingCollection();
            return;
        }
        if (!hasBlePermissions()) {
            startAfterPermission = targetSensorId != null;
            requestBlePermissions();
            return;
        }
        if (Build.VERSION.SDK_INT < 31 && !isLocationEnabled()) {
            status.setText(R.string.location_services_disabled);
            return;
        }
        scanning = true;
        updateCollectButtons();
        scanner.start(SensorIntegration.DECODER, targetSensorId, new BleScanner.Listener() {
            @Override public void onTick(int secondsRemaining) {
                status.setText(getString(R.string.scan_countdown, secondsRemaining));
            }

            @Override public void onComplete(PacketSelection.Result result) {
                scanning = false;
                if (result.packet != null) {
                    upload(result.packet, SensorIntegration.labTransport(MainActivity.this));
                } else {
                    status.setText(result.error == PacketSelection.Error.NO_SENSOR && targetSensorId != null
                            ? "선택한 센서 " + targetSensorId + "의 신호를 찾지 못했어요."
                            : messageForCode(result.error.name()));
                    updateCollectButtons();
                }
            }

            @Override public void onError(String message) {
                scanning = false;
                status.setText(message);
                updateCollectButtons();
            }
        });
    }

    private void collectFixture() {
        Instant now = Instant.now();
        byte[] sample = ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN)
                .put((byte) 12).putShort((short) 312).putShort((short) 612)
                .putLong(now.getEpochSecond()).array();
        PacketSelection.Result selected = PacketSelection.select(
                java.util.Collections.singletonList(FixturePacket.decode(sample, -67)), now);
        SensorPacket fixture = selected.packet;
        if (targetSensorId != null) {
            fixture = new SensorPacket(targetSensorId, null, fixture.temperatureC,
                    fixture.eco2Ppm, fixture.measuredAt, fixture.rssi);
        }
        upload(fixture, null);
    }

    private void upload(SensorPacket packet, LabUpload.Transport lab) {
        busy = true;
        status.setText("수집 데이터를 저장하는 중…");
        updateCollectButtons();
        NETWORK.execute(() -> {
            try {
                CollectResult result = uploads.send(
                        storage.getString("token", ""), packet, lab);
                onScreen(() -> {
                    busy = false;
                    if (result == null) {
                        showCollect("다시 보낼 수집이 없어요.");
                    } else {
                        showUploadReceipt(result);
                    }
                });
            } catch (IOException | JSONException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                onScreen(() -> {
                    busy = false;
                    if (Session.restartIfUnauthorized(this, e)) {
                        return;
                    }
                    if (e instanceof CollectionUpload.PendingCollectionException) {
                        showPendingCollection();
                        return;
                    }
                    status.setText(messageFor(e));
                    updateCollectButtons();
                });
            }
        });
    }

    private void showPendingCollection() {
        status.setText("저장 완료를 확인하지 못한 수집이 있어요. 먼저 업로드를 다시 시도해 주세요.");
        updateCollectButtons();
    }

    private void showUploadReceipt(CollectResult result) {
        // U5 shows the saved collection, including the lab status and 0P reasons.
        startActivity(CollectResultActivity.intent(this, result));
        finish();
    }

    private boolean isLocationEnabled() {
        LocationManager manager = getSystemService(LocationManager.class);
        if (Build.VERSION.SDK_INT >= 28) {
            return manager.isLocationEnabled();
        }
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    private String[] blePermissions() {
        if (Build.VERSION.SDK_INT >= 31) {
            return new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
        }
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION};
    }

    private boolean hasBlePermissions() {
        for (String permission : blePermissions()) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestBlePermissions() {
        if (hasBlePermissions()) {
            status.setText("수집 권한을 허용했어요.");
        } else {
            requestPermissions(blePermissions(), BLE_PERMISSION_REQUEST);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == BLE_PERMISSION_REQUEST) {
            boolean granted = hasBlePermissions();
            status.setText(!granted ? "기기 설정에서 주변 기기와 정확한 위치 권한을 허용해 주세요."
                    : setupAwaitingPermission ? "수집 권한을 허용했어요. 버튼을 다시 눌러 주세요."
                    : "수집 권한을 허용했어요.");
            setupAwaitingPermission = false;
            boolean start = startAfterPermission && hasBlePermissions();
            startAfterPermission = false;
            if (start) {
                startCollection();
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_START_AFTER_PERMISSION, startAfterPermission);
        if (places != null && screen == places.card) {
            ArrayList<String> chosen = places.loaded ? new ArrayList<>(places.map.chosen()) : places.restored;
            if (chosen != null) {
                outState.putStringArrayList(STATE_PLACES_CHOSEN, chosen);
            }
            outState.putBoolean(STATE_PLACES_SETTINGS, !places.onboarding);
            outState.putString(STATE_PLACES_ENTRY, places.entry.name());
        }
    }

    /** The step 3 entry before a recreation (only its home notice depends on it). */
    private static Entry savedEntry(Bundle state) {
        String name = state == null ? null : state.getString(STATE_PLACES_ENTRY);
        for (Entry entry : Entry.values()) {
            if (entry.name().equals(name)) {
                return entry;
            }
        }
        return Entry.RESUMED;
    }

    @Override protected void onDestroy() {
        unregisterSavingBack();
        super.onDestroy();
    }

    @Override protected void onStop() {
        super.onStop();
        if (scanning) {
            scanner.stop();
            scanning = false;
            status.setText("스캔을 중지했어요. 수집하기를 눌러 다시 시작할 수 있어요.");
            updateCollectButtons();
        }
    }

    private void onScreen(Runnable action) {
        runOnUiThread(() -> {
            if (!isDestroyed() && !isFinishing()) {
                action.run();
            }
        });
    }

    private String messageFor(Exception e) {
        if (e instanceof SocketTimeoutException) {
            return getString(R.string.server_response_timeout);
        }
        if (e instanceof ClosetApi.ApiFailure) {
            ClosetApi.ApiFailure failure = (ClosetApi.ApiFailure) e;
            if (failure.status == 401) {
                return messageForCode("UNAUTHORIZED");
            }
            return messageForCode(failure.code);
        }
        return "서버 응답을 확인하지 못했어요. 연결을 확인한 뒤 다시 시도해 주세요.";
    }

    private String messageForCode(String code) {
        switch (code) {
            case "NO_SENSOR": return "주변에 수집할 수 있는 센서를 찾지 못했어요.";
            case "WEAK_SIGNAL": return "센서에 더 가까이 가서 다시 시도해 주세요.";
            case "STALE_PACKET": return "측정 시각이 유효한 센서 값을 찾지 못했어요. 새 측정 후 다시 시도해 주세요.";
            case "SENSOR_READ_FAIL": return "센서가 유효한 측정값을 보내지 않았어요.";
            case "OUT_OF_RANGE": return "센서 기온이 수집 범위를 벗어났어요.";
            case "UNKNOWN_SENSOR": return "아직 등록되지 않은 센서예요.";
            case "INVALID_FIELD": return "서버가 수집값 또는 입력 형식을 확인하지 못했어요.";
            case "REQUEST_ID_CONFLICT": return "서버에 같은 번호의 다른 수집이 있어요. 새로 수집해 주세요.";
            case "UNAUTHORIZED": return "익명 계정 인증에 실패했어요. 서버 관리자에게 문의해 주세요.";
            case "SERVER_UNCONFIGURED": return "앱 빌드에 API 서버 주소를 설정해 주세요.";
            default: return "서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.";
        }
    }
}
