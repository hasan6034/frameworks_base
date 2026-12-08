/*
 * Copyright (C) 2019 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.theme;

import static android.util.TypedValue.TYPE_INT_COLOR_ARGB8;

import static com.android.systemui.Flags.hardwareColorStyles;
import static com.android.systemui.Flags.themeOverlayControllerWakefulnessDeprecation;
import static com.android.systemui.keyguard.WakefulnessLifecycle.WAKEFULNESS_ASLEEP;
import static com.android.systemui.monet.ColorScheme.GOOGLE_BLUE;
import static com.android.systemui.theme.ThemeOverlayApplier.COLOR_SOURCE_HOME;
import static com.android.systemui.theme.ThemeOverlayApplier.COLOR_SOURCE_LOCK;
import static com.android.systemui.theme.ThemeOverlayApplier.COLOR_SOURCE_PRESET;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_ACCENT_COLOR;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_ALPHA_SHAPE;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_DYNAMIC_COLOR;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_SYSTEM_PALETTE;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_THEME_STYLE;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_COLOR_BOTH;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_COLOR_INDEX;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_COLOR_SOURCE;
import static com.android.systemui.theme.ThemeOverlayApplier.TIMESTAMP_FIELD;

import android.app.ActivityManager;
import android.app.UiModeManager;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.app.WallpaperManager.OnColorsChangedListener;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.om.FabricatedOverlay;
import android.content.om.OverlayIdentifier;
import android.content.pm.UserInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.content.theming.ThemeStyle;
import android.database.ContentObserver;
import android.graphics.Color;
import android.net.Uri;
import android.os.Handler;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.ArrayMap;
import android.util.ArraySet;
import android.util.Log;
import android.util.Pair;
import android.util.SparseArray;
import android.util.SparseIntArray;
import android.util.TypedValue;

import com.android.internal.graphics.alpha.AlphaPalette;
import com.android.internal.graphics.alpha.AlphaShapePolicy;
import com.android.internal.graphics.alpha.AlphaThemeSettings;
import com.android.internal.graphics.drawable.AlphaSliderDrawable;
import com.android.internal.graphics.drawable.AlphaSwitchDrawable;
import com.android.internal.graphics.drawable.AlphaVariationSurfaces;

import androidx.annotation.NonNull;
import androidx.annotation.VisibleForTesting;

import com.android.systemui.CoreStartable;
import com.android.systemui.Dumpable;
import com.android.systemui.broadcast.BroadcastDispatcher;
import com.android.systemui.dagger.SysUISingleton;
import com.android.systemui.dagger.qualifiers.Background;
import com.android.systemui.dagger.qualifiers.Main;
import com.android.systemui.dump.DumpManager;
import com.android.systemui.flags.FeatureFlags;
import com.android.systemui.flags.Flags;
import com.android.systemui.flags.SystemPropertiesHelper;
import com.android.systemui.keyguard.WakefulnessLifecycle;
import com.android.systemui.keyguard.domain.interactor.KeyguardTransitionInteractor;
import com.android.systemui.keyguard.shared.model.KeyguardState;
import com.android.systemui.monet.ColorScheme;
import com.android.systemui.monet.DynamicColors;
import com.android.systemui.settings.UserTracker;
import com.android.systemui.statusbar.policy.DeviceProvisionedController;
import com.android.systemui.statusbar.policy.DeviceProvisionedController.DeviceProvisionedListener;
import com.android.systemui.user.utils.UserScopedService;
import com.android.systemui.util.kotlin.JavaAdapter;
import com.android.systemui.util.settings.SecureSettings;

import com.google.ux.material.libmonet.dynamiccolor.DynamicColor;
import com.google.ux.material.libmonet.dynamiccolor.MaterialDynamicColors;

import kotlinx.coroutines.flow.Flow;
import kotlinx.coroutines.flow.StateFlow;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import javax.inject.Inject;

/**
 * Controls the application of theme overlays across the system for all users.
 * This service is responsible for:
 * - Observing changes to Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES and applying the
 * corresponding overlays across the system
 * - Observing user switches, applying the overlays for the current user to user 0 (for systemui)
 * - Observing work profile changes and applying overlays from the primary user to their
 * associated work profiles
 */
@SysUISingleton
public class ThemeOverlayController implements CoreStartable, Dumpable {
    protected static final String TAG = "ThemeOverlayController";
    private static final boolean DEBUG = false;

    private static final String KEY_COLOR_PALETTE_VERSION = "global_color_palette_version";

    // The wallpaper colors source is always the home wallpaper.
    private static final int WALLPAPER_COLORS_SOURCE = WallpaperManager.FLAG_SYSTEM;

    private final ThemeOverlayApplier mThemeManager;
    private final UserManager mUserManager;
    private final BroadcastDispatcher mBroadcastDispatcher;
    private final Executor mBgExecutor;
    private final SecureSettings mSecureSettings;
    private final Executor mMainExecutor;
    private final Handler mBgHandler;
    private final Context mContext;
    private final boolean mIsMonetEnabled;
    private final UserTracker mUserTracker;
    private final DeviceProvisionedController mDeviceProvisionedController;
    private final Resources mResources;
    // Current wallpaper colors associated to a user.
    @VisibleForTesting
    protected final SparseArray<WallpaperColors> mCurrentColors = new SparseArray<>();
    private final WallpaperManager mWallpaperManager;
    private final ActivityManager mActivityManager;
    protected final SystemPropertiesHelper mSystemPropertiesHelper;
    @VisibleForTesting
    protected ColorScheme mColorScheme;
    // If fabricated overlays were already created for the current theme.
    private boolean mNeedsOverlayCreation;
    // Dominant color extracted from wallpaper, NOT the color used on the overlay
    protected int mMainWallpaperColor = Color.TRANSPARENT;
    // UI contrast as reported by UiModeManager
    private double mContrast = 0.0;
    // Theme variant: Vibrant, Tonal, Expressive, etc
    @VisibleForTesting
    @ThemeStyle.Type
    protected int mThemeStyle = ThemeStyle.TONAL_SPOT;
    // Accent colors overlay
    private FabricatedOverlay mAccentOverlay;
    // Neutral system colors overlay
    private FabricatedOverlay mNeutralOverlay;
    // Dynamic colors overlay
    private FabricatedOverlay mDynamicOverlay;
    // One independent corner policy for every object material.
    private FabricatedOverlay mShapeOverlay;
    // If wallpaper color event will be accepted and change the UI colors.
    private boolean mAcceptColorEvents = true;
    // If non-null (per user), colors that were sent to the framework, and processing was deferred
    // until the next time the screen is off.
    private final SparseArray<WallpaperColors> mDeferredWallpaperColors = new SparseArray<>();
    private final SparseIntArray mDeferredWallpaperColorsFlags = new SparseIntArray();
    private final WakefulnessLifecycle mWakefulnessLifecycle;
    private final JavaAdapter mJavaAdapter;
    private final KeyguardTransitionInteractor mKeyguardTransitionInteractor;
    private final StateFlow<Boolean> mIsKeyguardOnAsleepState;
    private final UiModeManager mUiModeManager;
    private final UserScopedService<UiModeManager> mUiModeManagerProvider;
    private ColorScheme mDarkColorScheme;
    private ColorScheme mLightColorScheme;

    // Defers changing themes until Setup Wizard is done.
    private boolean mDeferredThemeEvaluation;
    // Determines if we should ignore THEME_CUSTOMIZATION_OVERLAY_PACKAGES setting changes.
    private boolean mSkipSettingChange;

    private final DeviceProvisionedListener mDeviceProvisionedListener =
            new DeviceProvisionedListener() {
                @Override
                public void onUserSetupChanged() {
                    if (!mDeviceProvisionedController.isCurrentUserSetup()) {
                        return;
                    }
                    if (!mDeferredThemeEvaluation) {
                        return;
                    }
                    Log.i(TAG, "Applying deferred theme");
                    mDeferredThemeEvaluation = false;
                    reevaluateSystemTheme(true /* forceReload */);
                }
            };

    private final OnColorsChangedListener mOnColorsChangedListener = new OnColorsChangedListener() {
        @Override
        public void onColorsChanged(WallpaperColors wallpaperColors, int which) {
            throw new IllegalStateException("This should never be invoked, all messages should "
                    + "arrive on the overload that has a user id");
        }

        @Override
        public void onColorsChanged(WallpaperColors wallpaperColors, int which, int userId) {
            if (!wallpaperColorsNeedUpdate(which)) {
                return;
            }
            WallpaperColors currentColors = mCurrentColors.get(userId);
            if (wallpaperColors != null && wallpaperColors.equals(currentColors)) {
                return;
            }
            boolean currentUser = userId == mUserTracker.getUserId();
            boolean isAsleep = themeOverlayControllerWakefulnessDeprecation()
                    ? ThemeOverlayController.this.mIsKeyguardOnAsleepState.getValue()
                    : mWakefulnessLifecycle.getWakefulness() != WAKEFULNESS_ASLEEP;

            if (currentUser && !mAcceptColorEvents && isAsleep) {
                mDeferredWallpaperColors.put(userId, wallpaperColors);
                mDeferredWallpaperColorsFlags.put(userId, which);
                Log.i(TAG, "colors received; processing deferred until screen off: "
                        + wallpaperColors + " user: " + userId);
                return;
            }

            if (currentUser && wallpaperColors != null) {
                mAcceptColorEvents = false;
                // Any cache of colors deferred for process is now stale.
                mDeferredWallpaperColors.put(userId, null);
                mDeferredWallpaperColorsFlags.put(userId, 0);
            }

            handleWallpaperColors(wallpaperColors, which, userId);
        }
    };

    private final UserTracker.Callback mUserTrackerCallback = new UserTracker.Callback() {
        @Override
        public void onUserChanged(int newUser, @NonNull Context userContext) {
            UiModeManager uiModeManager = mUiModeManagerProvider.forUser(
                    UserHandle.of(newUser));
            uiModeManager.removeContrastChangeListener(mContrastChangeListener);
            uiModeManager.addContrastChangeListener(mMainExecutor, mContrastChangeListener);
            mContrast = uiModeManager.getContrast();
            AlphaThemeSettings.ensureInitialized(mContext.getContentResolver(), newUser);

            boolean isManagedProfile = mUserManager.isManagedProfile(newUser);
            if (!mDeviceProvisionedController.isCurrentUserSetup() && isManagedProfile) {
                Log.i(TAG, "User setup not finished when new user event was received. "
                        + "Deferring... Managed profile? " + isManagedProfile);
                return;
            }

            if (DEBUG) Log.d(TAG, "Updating overlays for user switch / profile added.");
            reevaluateSystemTheme(true /* forceReload */);
        }
    };

    private boolean shouldForceReloadForVersion() {
        String storedVersion = Settings.Global.getString(mContext.getContentResolver(),
                KEY_COLOR_PALETTE_VERSION);
        String currentVersion = mSystemPropertiesHelper.get("ro.build.date.utc", null);

        if (TextUtils.isEmpty(currentVersion)) {
            Log.i(TAG, "Palette version missing. Refreshing overlays");
            return true;
        }

        if (storedVersion != null && Objects.equals(storedVersion, currentVersion)) return false;

        Log.i(TAG, "Palette version bumped from " + storedVersion + " to " + currentVersion);
        Settings.Global.putString(mContext.getContentResolver(), KEY_COLOR_PALETTE_VERSION,
                currentVersion);
        return true;
    }

    private final UiModeManager.ContrastChangeListener mContrastChangeListener = contrast -> {
        mContrast = contrast;
        // Force reload so that we update even when the main color has not changed
        reevaluateSystemTheme(true /* forceReload */);
    };

    private boolean isSeedColorSet(JSONObject jsonObject, WallpaperColors newWallpaperColors) {
        if (newWallpaperColors == null) {
            return false;
        }
        // Gets the color that was overridden in the theme setting if any.
        String sysPaletteColor = (String) jsonObject.opt(OVERLAY_CATEGORY_SYSTEM_PALETTE);
        if (sysPaletteColor == null) {
            return false;
        }
        if (!sysPaletteColor.startsWith("#")) {
            sysPaletteColor = "#" + sysPaletteColor;
        }
        final int systemPaletteColorArgb = Color.parseColor(sysPaletteColor);
        // Gets seed colors from incoming {@link WallpaperColors} instance.
        List<Integer> seedColors = ColorScheme.getSeedColors(newWallpaperColors);
        for (int seedColor : seedColors) {
            // The seed color from incoming {@link WallpaperColors} instance
            // was set as color override.
            if (seedColor == systemPaletteColorArgb) {
                if (DEBUG) {
                    Log.d(TAG, "Same as previous set system palette: " + sysPaletteColor);
                }
                return true;
            }
        }
        return false;
    }

    private void handleWallpaperColors(WallpaperColors wallpaperColors, int flags, int userId) {
        final int currentUser = mUserTracker.getUserId();
        final boolean hadWallpaperColors = mCurrentColors.get(userId) != null;
        boolean wallpaperColorsNeedUpdate = wallpaperColorsNeedUpdate(flags);
        if (wallpaperColorsNeedUpdate) {
            mCurrentColors.put(userId, wallpaperColors);
            if (DEBUG) Log.d(TAG, "got new colors: " + wallpaperColors + " where: " + flags);
        }
        // An Alpha style still records the wallpaper, so going back to Monet starts from the
        // current one, but it neither rewrites the Monet settings nor regenerates.
        if (!useMonetEngine()) {
            return;
        }

        if (userId != currentUser) {
            Log.d(TAG, "Colors " + wallpaperColors + " for user " + userId + ". "
                    + "Not for current user: " + currentUser);
            return;
        }

        if (mDeviceProvisionedController != null
                && !mDeviceProvisionedController.isCurrentUserSetup()) {
            if (hadWallpaperColors) {
                Log.i(TAG, "Wallpaper color event deferred until setup is finished: "
                        + wallpaperColors);
                mDeferredThemeEvaluation = true;
                return;
            } else if (mDeferredThemeEvaluation) {
                Log.i(TAG, "Wallpaper color event received, but we already were deferring eval: "
                        + wallpaperColors);
                return;
            } else {
                if (DEBUG) {
                    Log.i(TAG, "During user setup, but allowing first color event: had? "
                            + hadWallpaperColors + " has? " + (mCurrentColors.get(userId) != null));
                }
            }
        }
        // Check if we need to reset to default colors (if a color override was set that is sourced
        // from the wallpaper)
        String overlayPackageJson = mSecureSettings.getStringForUser(
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                currentUser);
        boolean isDestinationBoth = (flags == (WallpaperManager.FLAG_SYSTEM
                | WallpaperManager.FLAG_LOCK));
        boolean isDestinationHomeOnly = (flags == WallpaperManager.FLAG_SYSTEM);
        try {
            JSONObject jsonObject = (overlayPackageJson == null) ? new JSONObject()
                    : new JSONObject(overlayPackageJson);
            // The latest applied wallpaper should be the source of system colors when:
            // There is not preset color applied and the incoming wallpaper color is not applied
            String wallpaperPickerColorSource = jsonObject.optString(OVERLAY_COLOR_SOURCE);
            boolean userChosePresetColor = COLOR_SOURCE_PRESET.equals(wallpaperPickerColorSource);
            boolean userChoseLockScreenColor = COLOR_SOURCE_LOCK.equals(wallpaperPickerColorSource);
            boolean preserveLockScreenColor = isDestinationHomeOnly && userChoseLockScreenColor;

            if (!userChosePresetColor && !preserveLockScreenColor && wallpaperColorsNeedUpdate
                    && !isSeedColorSet(jsonObject, wallpaperColors)) {
                mSkipSettingChange = true;
                if (jsonObject.has(OVERLAY_CATEGORY_ACCENT_COLOR) || jsonObject.has(
                        OVERLAY_CATEGORY_SYSTEM_PALETTE)) {
                    jsonObject.remove(OVERLAY_CATEGORY_DYNAMIC_COLOR);
                    jsonObject.remove(OVERLAY_CATEGORY_ACCENT_COLOR);
                    jsonObject.remove(OVERLAY_CATEGORY_SYSTEM_PALETTE);
                    jsonObject.remove(OVERLAY_COLOR_INDEX);
                }
                // Keep color_both value because users can change either or both home and
                // lock screen wallpapers.
                jsonObject.put(OVERLAY_COLOR_BOTH, isDestinationBoth ? "1" : "0");

                jsonObject.put(OVERLAY_COLOR_SOURCE,
                        (flags == WallpaperManager.FLAG_LOCK) ? COLOR_SOURCE_LOCK
                                : COLOR_SOURCE_HOME);
                jsonObject.put(TIMESTAMP_FIELD, System.currentTimeMillis());
                if (DEBUG) {
                    Log.d(TAG, "Updating theme setting from "
                            + overlayPackageJson + " to " + jsonObject.toString());
                }
                mSecureSettings.putStringForUser(
                        Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                        jsonObject.toString(), UserHandle.USER_CURRENT);
            }
        } catch (JSONException e) {
            Log.i(TAG, "Failed to parse THEME_CUSTOMIZATION_OVERLAY_PACKAGES.", e);
        }
        reevaluateSystemTheme(false /* forceReload */);
    }

    private final BroadcastReceiver mBroadcastReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            boolean newProfile = Intent.ACTION_PROFILE_ADDED.equals(intent.getAction());
            if (newProfile) {
                UserHandle newUserHandle = intent.getParcelableExtra(Intent.EXTRA_USER,
                        android.os.UserHandle.class);
                boolean isManagedProfile =
                        mUserManager.isManagedProfile(newUserHandle.getIdentifier());
                if (!mDeviceProvisionedController.isUserSetup(newUserHandle.getIdentifier())
                        && isManagedProfile) {
                    Log.i(TAG, "User setup not finished when " + intent.getAction() 
                            + " was received. Deferring... Managed profile? " + isManagedProfile);
                    return;
                }
                if (isPrivateProfile(newUserHandle)) {
                    mDeferredThemeEvaluation = true;
                    Log.i(TAG, "Deferring theme for private profile till user setup is complete");
                    return;
                }
                if (DEBUG) Log.d(TAG, "Updating overlays for user switch / profile added.");
                reevaluateSystemTheme(true /* forceReload */);
            } else if (Intent.ACTION_WALLPAPER_CHANGED.equals(intent.getAction())) {
                if (intent.getBooleanExtra(WallpaperManager.EXTRA_FROM_FOREGROUND_APP, false)) {
                    mAcceptColorEvents = true;
                    Log.i(TAG, "Wallpaper changed, allowing color events again");
                } else {
                    Log.i(TAG, "Wallpaper changed from background app, "
                            + "keep deferring color events. Accepting: " + mAcceptColorEvents);
                }
            }
        }
    };

    @Inject
    public ThemeOverlayController(
            Context context,
            BroadcastDispatcher broadcastDispatcher,
            @Background Handler bgHandler,
            @Main Executor mainExecutor,
            @Background Executor bgExecutor,
            ThemeOverlayApplier themeOverlayApplier,
            SecureSettings secureSettings,
            WallpaperManager wallpaperManager,
            UserManager userManager,
            DeviceProvisionedController deviceProvisionedController,
            UserTracker userTracker,
            DumpManager dumpManager,
            FeatureFlags featureFlags,
            @Main Resources resources,
            WakefulnessLifecycle wakefulnessLifecycle,
            JavaAdapter javaAdapter,
            KeyguardTransitionInteractor keyguardTransitionInteractor,
            UiModeManager uiModeManager, // TODO(b/362682063) legacy argument, remove
            UserScopedService<UiModeManager> uiModeManagerProvider,
            ActivityManager activityManager,
            SystemPropertiesHelper systemPropertiesHelper
    ) {
        mContext = context;
        mIsMonetEnabled = featureFlags.isEnabled(Flags.MONET);
        mDeviceProvisionedController = deviceProvisionedController;
        mBroadcastDispatcher = broadcastDispatcher;
        mUserManager = userManager;
        mBgExecutor = bgExecutor;
        mMainExecutor = mainExecutor;
        mBgHandler = bgHandler;
        mThemeManager = themeOverlayApplier;
        mSecureSettings = secureSettings;
        mWallpaperManager = wallpaperManager;
        mUserTracker = userTracker;
        mResources = resources;
        mWakefulnessLifecycle = wakefulnessLifecycle;
        mJavaAdapter = javaAdapter;
        mKeyguardTransitionInteractor = keyguardTransitionInteractor;
        mUiModeManager = uiModeManager;
        mUiModeManagerProvider = uiModeManagerProvider;
        mActivityManager = activityManager;
        mSystemPropertiesHelper = systemPropertiesHelper;
        dumpManager.registerDumpable(TAG, this);

        Flow<Boolean> isFinishedInAsleepStateFlow = mKeyguardTransitionInteractor
                .isFinishedInStateWhereWithScene(KeyguardState.Companion::deviceIsAsleepInState);

        mIsKeyguardOnAsleepState = mJavaAdapter.stateInApp(isFinishedInAsleepStateFlow, false);
    }

    @Override
    public void start() {
        if (DEBUG) Log.d(TAG, "Start");
        AlphaThemeSettings.ensureInitialized(mContext.getContentResolver(),
                mUserTracker.getUserId());
        final IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PROFILE_ADDED);
        filter.addAction(Intent.ACTION_WALLPAPER_CHANGED);
        mBroadcastDispatcher.registerReceiver(mBroadcastReceiver, filter, mMainExecutor,
                UserHandle.ALL);
        mSecureSettings.registerContentObserverForUserSync(
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                false,
                new ContentObserver(mBgHandler) {
                    @Override
                    public void onChange(boolean selfChange, Collection<Uri> collection, int flags,
                            int userId) {
                        if (DEBUG) Log.d(TAG, "Overlay changed for user: " + userId);
                        if (mUserTracker.getUserId() != userId) {
                            return;
                        }
                        if (!mDeviceProvisionedController.isUserSetup(userId)) {
                            Log.i(TAG, "Theme application deferred when setting changed.");
                            mDeferredThemeEvaluation = true;
                            return;
                        }
                        if (mSkipSettingChange) {
                            if (DEBUG) Log.d(TAG, "Skipping setting change");
                            mSkipSettingChange = false;
                            return;
                        }
                        reevaluateSystemTheme(true /* forceReload */);
                    }
                },
                UserHandle.USER_ALL);

        int userId = mUserTracker.getUserId();
        UiModeManager uiModeManager = mUiModeManagerProvider.forUser(UserHandle.of(userId));
        uiModeManager.addContrastChangeListener(mMainExecutor, mContrastChangeListener);
        mContrast = uiModeManager.getContrast();

        // All wallpaper color and keyguard logic only applies when Monet is enabled.
        if (!mIsMonetEnabled) {
            return;
        }

        mUserTracker.addCallback(mUserTrackerCallback, mMainExecutor);
        mDeviceProvisionedController.addCallback(mDeviceProvisionedListener);


        // Condition only applies when booting to Setup Wizard.
        // We should check if the device has specific hardware color styles, load the relative
        // color palette and more also save the setting in our shared setting with ThemePicker.
        WallpaperColors systemColor;
        if (hardwareColorStyles() && !mDeviceProvisionedController.isCurrentUserSetup()) {
            HardwareDefaultSetting defaultSettings = getThemeSettingsDefaults();
            mThemeStyle = defaultSettings.style;

            // we only use the first color anyway, so we can pass only the single color we have
            systemColor = new WallpaperColors(
                    /*primaryColor*/ defaultSettings.seedColor,
                    /*secondaryColor*/ defaultSettings.seedColor,
                    /*tertiaryColor*/ defaultSettings.seedColor
            );

            /* We update the json in THEME_CUSTOMIZATION_OVERLAY_PACKAGES to reflect the preset. */
            final String overlayPackageJson = Objects.requireNonNullElse(
                    mSecureSettings.getStringForUser(
                            Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                            userId),
                    "{}"
            );

            try {
                JSONObject object = new JSONObject(overlayPackageJson);
                int seedColor = defaultSettings.seedColor.toArgb();
                String seedColorStr = String.format("%06X", 0xFFFFFF & seedColor);
                if (Objects.equals(defaultSettings.colorSource, COLOR_SOURCE_PRESET)) {
                    object.put(OVERLAY_CATEGORY_SYSTEM_PALETTE, seedColorStr);
                    object.put(OVERLAY_CATEGORY_ACCENT_COLOR, seedColorStr);
                }
                object.put(OVERLAY_COLOR_SOURCE, defaultSettings.colorSource);
                object.put(OVERLAY_CATEGORY_THEME_STYLE, ThemeStyle.toString(mThemeStyle));

                mSecureSettings.putStringForUser(
                        Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, object.toString(),
                        UserHandle.USER_CURRENT);

                Log.d(TAG, "Hardware Color Defaults loaded: " + object.toString());

            } catch (JSONException e) {
                Log.d(TAG, "Failed to store hardware color defaults in "
                        + "THEME_CUSTOMIZATION_OVERLAY_PACKAGES.", e);
            }

            // now we have to update

        } else {
            systemColor = getWallpaperColors();
        }

        // Upon boot, make sure we have the most up to date colors
        Runnable updateColors = () -> {
            if (DEBUG) Log.d(TAG, "Boot colors: " + systemColor);
            mCurrentColors.put(mUserTracker.getUserId(), systemColor);
            reevaluateSystemTheme(shouldForceReloadForVersion());
        };

        // Whenever we're going directly to setup wizard, we need to process colors synchronously,
        // otherwise we'll see some jank when the activity is recreated.
        if (!mDeviceProvisionedController.isCurrentUserSetup()) {
            mMainExecutor.execute(updateColors);
        } else {
            mBgExecutor.execute(updateColors);
        }

        mWallpaperManager.addOnColorsChangedListener(mOnColorsChangedListener, null,
                UserHandle.USER_ALL);

        Runnable whenAsleepHandler = () -> {
            final WallpaperColors colors = mDeferredWallpaperColors.get(userId);
            if (colors != null) {
                int flags = mDeferredWallpaperColorsFlags.get(userId);

                mDeferredWallpaperColors.put(userId, null);
                mDeferredWallpaperColorsFlags.put(userId, 0);

                handleWallpaperColors(colors, flags, userId);
            }
        };

        if (themeOverlayControllerWakefulnessDeprecation()) {
            mJavaAdapter.alwaysCollectFlow(
                    mKeyguardTransitionInteractor.isFinishedIn(KeyguardState.DOZING),
                    isFinishedInDozing -> {
                        if (isFinishedInDozing) whenAsleepHandler.run();
                    });
        } else {
            mWakefulnessLifecycle.addObserver(new WakefulnessLifecycle.Observer() {
                @Override
                public void onFinishedGoingToSleep() {
                    whenAsleepHandler.run();
                }
            });
        }
    }

    private void reevaluateSystemTheme(boolean forceReload) {
        final WallpaperColors currentColors = mCurrentColors.get(mUserTracker.getUserId());
        final int mainColor;
        if (currentColors == null) {
            mainColor = Color.TRANSPARENT;
        } else {
            mainColor = getNeutralColor(currentColors);
        }

        if (mMainWallpaperColor == mainColor && !forceReload
                && (useMonetEngine() || mDynamicOverlay != null)) {
            return;
        }
        mMainWallpaperColor = mainColor;

        if (useMonetEngine()) {
            mThemeStyle = fetchThemeStyleFromSetting();
            createOverlays(mMainWallpaperColor);
            mNeedsOverlayCreation = true;
            if (DEBUG) {
                Log.d(TAG, "fetched overlays. accent: " + mAccentOverlay
                        + " neutral: " + mNeutralOverlay + " dynamic: " + mDynamicOverlay);
            }
        } else {
            createAlphaOverlays();
        }

        createShapeOverlay();

        updateThemeOverlays(forceReload);
    }

    /**
     * Return the main theme color from a given {@link WallpaperColors} instance.
     */
    protected int getNeutralColor(@NonNull WallpaperColors wallpaperColors) {
        return ColorScheme.getSeedColor(wallpaperColors);
    }

    protected int getAccentColor(@NonNull WallpaperColors wallpaperColors) {
        return ColorScheme.getSeedColor(wallpaperColors);
    }

    @VisibleForTesting
    protected boolean isNightMode() {
        return (mResources.getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @VisibleForTesting
    protected FabricatedOverlay newFabricatedOverlay(String name) {
        return new FabricatedOverlay.Builder("com.android.systemui", name, "android").build();
    }

    private void createShapeOverlay() {
        final AlphaThemeSettings.Selection selection = AlphaThemeSettings.read(
                mContext.getContentResolver(), mUserTracker.getUserId());
        final String policy = selection.shapePolicy;
        mShapeOverlay = newFabricatedOverlay("alpha_shape");
        for (int i = 0; i < AlphaShapePolicy.resourceCount(); i++) {
            setShapeDimension(AlphaShapePolicy.resourceName(i),
                    AlphaShapePolicy.radiusDp(policy, i, selection.styleOverlay));
        }
        mShapeOverlay.setResourceValue("android:integer/alpha_style_switch",
                TypedValue.TYPE_INT_DEC,
                AlphaSwitchDrawable.design(selection.styleOverlay, selection.switchChoice), null);
        mShapeOverlay.setResourceValue("android:integer/alpha_style_slider",
                TypedValue.TYPE_INT_DEC,
                AlphaSliderDrawable.design(selection.styleOverlay, selection.sliderChoice), null);
        mShapeOverlay.setResourceValue("android:integer/alpha_style_qs",
                TypedValue.TYPE_INT_DEC,
                AlphaSliderDrawable.design(selection.styleOverlay, selection.qsChoice), null);
        mShapeOverlay.setResourceValue("android:integer/alpha_style_variation",
                TypedValue.TYPE_INT_DEC,
                AlphaVariationSurfaces.variation(selection.styleOverlay, selection.variation),
                null);
        mShapeOverlay.setResourceValue("android:bool/alpha_background_tinted",
                TypedValue.TYPE_INT_BOOLEAN,
                !selection.alphaPalette || AlphaPalette.tintedSurfaces(selection.background)
                        ? 1 : 0,
                null);
        final boolean nativeShape = AlphaShapePolicy.NATIVE.equals(policy);
        mShapeOverlay.setResourceValue("android:bool/alpha_shape_native",
                TypedValue.TYPE_INT_BOOLEAN, nativeShape ? 1 : 0, null);
        if (!nativeShape || selection.styleOverlay != null || selection.alphaPalette) {
            mShapeOverlay.setResourceValue("android:bool/alpha_theme_aosp",
                    TypedValue.TYPE_INT_BOOLEAN, 0, null);
        }
        // Native keeps Stock's original corners. An explicit Stock preset reaches its AOSP
        // slots; custom style overlays already refer to the alpha_shape_* resources above.
        if (!nativeShape && selection.styleOverlay == null) {
            setShapeDimension("config_dialogCornerRadius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.DIALOG));
            setShapeDimension("dialog_corner_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.DIALOG));
            setShapeDimension("config_buttonCornerRadius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.BUTTON));
            setShapeDimension("control_corner_material",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.CONTROL));
            setShapeDimension("tooltip_corner_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.TOOLTIP));
            setShapeDimension("config_progressBarCornerRadius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.PROGRESS));
            setShapeDimension("progress_bar_corner_material",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.PROGRESS));
            setShapeDimension("alpha_style_progress_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.PROGRESS));
            setShapeDimension("alpha_style_group_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.GROUP));
            setShapeDimension("alpha_style_group_fill_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.GROUP));
            setShapeDimension("alpha_style_expressive_button_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.BUTTON));
            for (String surface : new String[] {"alpha_style_card_radius",
                    "alpha_style_banner_radius", "alpha_style_popup_radius",
                    "alpha_style_menu_radius", "alpha_style_volume_panel_radius",
                    "alpha_style_volume_bar_radius", "alpha_style_volume_slider_radius"}) {
                setShapeDimension(surface,
                        AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.GROUP));
            }
            setShapeDimension("alpha_style_volume_button_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.CONTROL));
            setShapeDimension("alpha_style_volume_mode_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.CONTROL));
            // One step rounder than the preference group. Native keeps the 40dp pill.
            setShapeDimension("alpha_style_search_radius",
                    AlphaShapePolicy.radiusDp(policy, AlphaShapePolicy.SEARCH));
        }
    }

    private void setShapeDimension(String name, int dp) {
        // Cast to float: the int overload encodes a resource data type, not a dp dimension.
        mShapeOverlay.setResourceValue("android:dimen/" + name, (float) dp,
                TypedValue.COMPLEX_UNIT_DIP, null);
    }

    @VisibleForTesting
    protected boolean isPrivateProfile(UserHandle userHandle) {
        Context usercontext = mContext.createContextAsUser(userHandle, 0);
        return usercontext.getSystemService(UserManager.class).isPrivateProfile();
    }

    private void createOverlays(int color) {
        mDarkColorScheme = new ColorScheme(color, true /* isDark */, mThemeStyle, mContrast);
        mLightColorScheme = new ColorScheme(color, false /* isDark */, mThemeStyle, mContrast);
        mColorScheme = isNightMode() ? mDarkColorScheme : mLightColorScheme;

        mAccentOverlay = newFabricatedOverlay("accent");
        assignColorsToOverlay(mAccentOverlay, DynamicColors.getAllAccentPalette());

        mNeutralOverlay = newFabricatedOverlay("neutral");
        assignColorsToOverlay(mNeutralOverlay, DynamicColors.getAllNeutralPalette());

        mDynamicOverlay = newFabricatedOverlay("dynamic");
        // Themed Colors
        assignColorsToOverlay(mDynamicOverlay, DynamicColors.getAllDynamicColorsMapped());
        // Fixed Colors
        assignColorsToOverlay(mDynamicOverlay, DynamicColors.getFixedColorsMapped());
        // Custom Colors
        assignColorsToOverlay(mDynamicOverlay, DynamicColors.getCustomColorsMapped());
        assignVariationInks(mDynamicOverlay, this::monetRoleColor);
    }

    /**
     * Same overlay slots Monet uses, filled from {@link AlphaPalette}. Does not rewrite the
     * Monet customization JSON.
     */
    private void createAlphaOverlays() {
        final AlphaThemeSettings.Selection selection = AlphaThemeSettings.read(
                mContext.getContentResolver(), mUserTracker.getUserId());
        final float contrast = (float) mContrast;
        final AlphaPalette.Tokens light = AlphaPalette.resolve(selection.palette,
                selection.primary, selection.background, false, contrast, selection.styleOverlay);
        final AlphaPalette.Tokens dark = AlphaPalette.resolve(selection.palette,
                selection.primary, selection.background, true, contrast, selection.styleOverlay);

        mAccentOverlay = newFabricatedOverlay("accent");
        assignAlphaColors(mAccentOverlay, DynamicColors.getAllAccentPalette(), light, dark);

        mNeutralOverlay = newFabricatedOverlay("neutral");
        assignAlphaColors(mNeutralOverlay, DynamicColors.getAllNeutralPalette(), light, dark);

        mDynamicOverlay = newFabricatedOverlay("dynamic");
        assignAlphaColors(mDynamicOverlay, DynamicColors.getAllDynamicColorsMapped(), light, dark);
        assignAlphaColors(mDynamicOverlay, DynamicColors.getFixedColorsMapped(), light, dark);
        assignAlphaColors(mDynamicOverlay, DynamicColors.getCustomColorsMapped(), light, dark);
        for (String role : AlphaPalette.THEME_ROLES) {
            String prefix = "android:color/system_" + role;
            mDynamicOverlay.setResourceValue(prefix + "_light", TYPE_INT_COLOR_ARGB8,
                    AlphaPalette.overlayColor(role, false, light, dark), null);
            mDynamicOverlay.setResourceValue(prefix + "_dark", TYPE_INT_COLOR_ARGB8,
                    AlphaPalette.overlayColor(role, true, light, dark), null);
        }
        assignVariationInks(mDynamicOverlay,
                (role, night) -> AlphaPalette.overlayColor("alpha_" + role, night, light, dark));
        mNeedsOverlayCreation = true;
    }

    /** A theme role's color, by its name without {@code alpha_} and the appearance. */
    private interface RoleColor {
        int get(String role, boolean night);
    }

    /**
     * Writes the button labels of the selected variation's own buttons: the alpha_role_*_ink
     * colors, which a resource can't pick by the variation. Its filled button's ink labels the
     * filled buttons, its outlined button's the tonal one. Under a style's own look nothing is
     * written, so each keeps the label of the style's own face.
     */
    private void assignVariationInks(FabricatedOverlay overlay, RoleColor color) {
        final AlphaThemeSettings.Selection selection = AlphaThemeSettings.read(
                mContext.getContentResolver(), mUserTracker.getUserId());
        final int variation = AlphaVariationSurfaces.variation(selection.styleOverlay,
                selection.variation);
        final String filled = AlphaVariationSurfaces.inkRole(variation,
                AlphaVariationSurfaces.FILLED);
        final String outlined = AlphaVariationSurfaces.inkRole(variation,
                AlphaVariationSurfaces.OUTLINED);
        if (filled == null || outlined == null) return;
        final String[][] inks = {
                {"alpha_filled_ink", filled},
                {"alpha_dialog_filled_ink", filled},
                {"alpha_tonal_ink", outlined},
        };
        for (String[] ink : inks) {
            final String prefix = "android:color/system_" + ink[0];
            overlay.setResourceValue(prefix + "_light", TYPE_INT_COLOR_ARGB8,
                    color.get(ink[1], false), null);
            overlay.setResourceValue(prefix + "_dark", TYPE_INT_COLOR_ARGB8,
                    color.get(ink[1], true), null);
        }
    }

    /**
     * A label role's color under Monet: the Material role alpha_theme.xml defaults it to. Only
     * the roles a variation labels its buttons with.
     */
    private int monetRoleColor(String role, boolean night) {
        final String material;
        if ("on_active".equals(role)) {
            material = "on_secondary_container";
        } else if ("text".equals(role)) {
            material = "on_surface";
        } else {
            material = "on_primary";
        }
        final ColorScheme scheme = night ? mDarkColorScheme : mLightColorScheme;
        for (Pair<String, DynamicColor> p : DynamicColors.getAllDynamicColorsMapped()) {
            if (p.first.equals(material)) return p.second.getArgb(scheme.getMaterialScheme());
        }
        throw new IllegalStateException("no Material role " + material);
    }

    private void assignAlphaColors(FabricatedOverlay overlay,
            List<Pair<String, DynamicColor>> colors, AlphaPalette.Tokens light,
            AlphaPalette.Tokens dark) {
        colors.forEach(p -> {
            String prefix = "android:color/system_" + p.first;
            overlay.setResourceValue(prefix + "_light", TYPE_INT_COLOR_ARGB8,
                    AlphaPalette.overlayColor(p.first, false, light, dark), null);
            overlay.setResourceValue(prefix + "_dark", TYPE_INT_COLOR_ARGB8,
                    AlphaPalette.overlayColor(p.first, true, light, dark), null);
        });
    }

    private void assignColorsToOverlay(FabricatedOverlay overlay,
            List<Pair<String, DynamicColor>> colors) {
        colors.forEach(p -> {
            String prefix = "android:color/system_" + p.first;

            overlay.setResourceValue(prefix + "_light", TYPE_INT_COLOR_ARGB8,
                    p.second.getArgb(mLightColorScheme.getMaterialScheme()), null);
            overlay.setResourceValue(prefix + "_dark", TYPE_INT_COLOR_ARGB8,
                    p.second.getArgb(mDarkColorScheme.getMaterialScheme()), null);
        });
    }

    /**
     * Checks if the color scheme in mColorScheme matches the current system palettes.
     *
     * @param managedProfiles List of managed profiles for this user.
     */
    private boolean colorSchemeIsApplied(Set<UserHandle> managedProfiles) {
        final ArraySet<UserHandle> allProfiles = new ArraySet<>(managedProfiles);
        allProfiles.add(UserHandle.SYSTEM);
        for (UserHandle userHandle : allProfiles) {
            Resources res = userHandle.isSystem()
                    ? mResources : mContext.createContextAsUser(userHandle, 0).getResources();
            Resources.Theme theme = mContext.getTheme();
            MaterialDynamicColors dynamicColors = new MaterialDynamicColors();
            if (!(res.getColor(android.R.color.system_accent1_500, theme)
                    == mColorScheme.getAccent1().getS500()
                    && res.getColor(android.R.color.system_accent2_500, theme)
                    == mColorScheme.getAccent2().getS500()
                    && res.getColor(android.R.color.system_accent3_500, theme)
                    == mColorScheme.getAccent3().getS500()
                    && res.getColor(android.R.color.system_neutral1_500, theme)
                    == mColorScheme.getNeutral1().getS500()
                    && res.getColor(android.R.color.system_neutral2_500, theme)
                    == mColorScheme.getNeutral2().getS500()
                    && res.getColor(android.R.color.system_outline_variant_dark, theme)
                    == dynamicColors.outlineVariant().getArgb(mDarkColorScheme.getMaterialScheme())
                    && res.getColor(android.R.color.system_outline_variant_light, theme)
                    == dynamicColors.outlineVariant().getArgb(mLightColorScheme.getMaterialScheme())
                    && res.getColor(android.R.color.system_primary_container_dark, theme)
                    == dynamicColors.primaryContainer().getArgb(
                    mDarkColorScheme.getMaterialScheme())
                    && res.getColor(android.R.color.system_primary_container_light, theme)
                    == dynamicColors.primaryContainer().getArgb(
                    mLightColorScheme.getMaterialScheme())
                    && res.getColor(android.R.color.system_primary_fixed, theme)
                    == dynamicColors.primaryFixed().getArgb(
                    mLightColorScheme.getMaterialScheme()))) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("StringCaseLocaleUsage") // Package name is not localized
    private void updateThemeOverlays(boolean forceUpdate) {
        final int currentUser = mUserTracker.getUserId();
        final String overlayPackageJson = mSecureSettings.getStringForUser(
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                currentUser);
        if (DEBUG) Log.d(TAG, "updateThemeOverlays. Setting: " + overlayPackageJson);
        final Map<String, OverlayIdentifier> categoryToPackage = new ArrayMap<>();
        if (!TextUtils.isEmpty(overlayPackageJson)) {
            try {
                JSONObject object = new JSONObject(overlayPackageJson);
                for (String category : ThemeOverlayApplier.THEME_CATEGORIES) {
                    if (object.has(category)) {
                        OverlayIdentifier identifier =
                                new OverlayIdentifier(object.getString(category));
                        categoryToPackage.put(category, identifier);
                    }
                }
            } catch (JSONException e) {
                Log.i(TAG, "Failed to parse THEME_CUSTOMIZATION_OVERLAY_PACKAGES.", e);
            }
        }
        // The style's overlays follow the record alone, never a package named in the JSON.
        ThemeOverlayApplier.ALPHA_STYLE_PACKAGE_SUFFIXES.keySet().forEach(
                categoryToPackage::remove);
        categoryToPackage.remove(OVERLAY_CATEGORY_ALPHA_SHAPE);
        final String selectedStyle = AlphaThemeSettings.read(mContext.getContentResolver(),
                currentUser).styleOverlay;
        // Above medium contrast, Atmos drops its glows and translucent coats for its solid
        // variant, and Dashboard glass's subpages take opaque Dashboard's faces. The selection
        // stays, so lowering the contrast brings the glass back.
        final String styleOverlay;
        if (mContrast <= 0.5) {
            styleOverlay = selectedStyle;
        } else if (AlphaThemeSettings.STYLE_ATMOS.equals(selectedStyle)) {
            styleOverlay = AlphaThemeSettings.STYLE_ATMOS_SOLID;
        } else if (AlphaThemeSettings.STYLE_DASHBOARD_GLASS.equals(selectedStyle)) {
            styleOverlay = AlphaThemeSettings.STYLE_DASHBOARD;
        } else {
            styleOverlay = selectedStyle;
        }
        if (styleOverlay != null) {
            ThemeOverlayApplier.ALPHA_STYLE_PACKAGE_SUFFIXES.forEach((category, suffix) ->
                    categoryToPackage.put(category, new OverlayIdentifier(styleOverlay + suffix)));
        }
        if (mShapeOverlay != null) {
            categoryToPackage.put(OVERLAY_CATEGORY_ALPHA_SHAPE, mShapeOverlay.getIdentifier());
        }

        // Let's generate system overlay if the style picker decided to override it.
        OverlayIdentifier systemPalette = categoryToPackage.get(OVERLAY_CATEGORY_SYSTEM_PALETTE);
        if (useMonetEngine() && systemPalette != null && systemPalette.getPackageName() != null) {
            try {
                String colorString = systemPalette.getPackageName().toLowerCase();
                if (!colorString.startsWith("#")) {
                    colorString = "#" + colorString;
                }
                createOverlays(Color.parseColor(colorString));
                mNeedsOverlayCreation = true;
                categoryToPackage.remove(OVERLAY_CATEGORY_SYSTEM_PALETTE);
                categoryToPackage.remove(OVERLAY_CATEGORY_ACCENT_COLOR);
                categoryToPackage.remove(OVERLAY_CATEGORY_DYNAMIC_COLOR);
            } catch (Exception e) {
                // Color.parseColor doesn't catch any exceptions from the calls it makes
                Log.w(TAG, "Invalid color definition: " + systemPalette.getPackageName(), e);
            }
        } else if (!useMonetEngine() && systemPalette != null) {
            try {
                // It's possible that we flipped the flag off and still have a @ColorInt in the
                // setting. We need to sanitize the input, otherwise the overlay transaction will
                // fail.
                categoryToPackage.remove(OVERLAY_CATEGORY_SYSTEM_PALETTE);
                categoryToPackage.remove(OVERLAY_CATEGORY_ACCENT_COLOR);
                categoryToPackage.remove(OVERLAY_CATEGORY_DYNAMIC_COLOR);
            } catch (NumberFormatException e) {
                // This is a package name. All good, let's continue
            }
        }

        // Compatibility with legacy themes, where full packages were defined, instead of just
        // colors.
        if (!categoryToPackage.containsKey(OVERLAY_CATEGORY_SYSTEM_PALETTE)
                && mNeutralOverlay != null) {
            categoryToPackage.put(OVERLAY_CATEGORY_SYSTEM_PALETTE,
                    mNeutralOverlay.getIdentifier());
        }
        if (!categoryToPackage.containsKey(OVERLAY_CATEGORY_ACCENT_COLOR)
                && mAccentOverlay != null) {
            categoryToPackage.put(OVERLAY_CATEGORY_ACCENT_COLOR, mAccentOverlay.getIdentifier());
        }
        if (!categoryToPackage.containsKey(OVERLAY_CATEGORY_DYNAMIC_COLOR)
                && mDynamicOverlay != null) {
            categoryToPackage.put(OVERLAY_CATEGORY_DYNAMIC_COLOR, mDynamicOverlay.getIdentifier());
        }

        Set<UserHandle> managedProfiles = new HashSet<>();
        for (UserInfo userInfo : mUserManager.getEnabledProfiles(currentUser)) {
            if (userInfo.isProfile()) {
                managedProfiles.add(userInfo.getUserHandle());
            }
        }

        final Runnable onCompleteCallback = () -> {
            Log.d(TAG, "ThemeHomeDelay: ThemeOverlayController ready with user "
                    + currentUser);
            mActivityManager.setThemeOverlayReady(currentUser);
        };

        if (DEBUG) {
            Log.d(TAG, "Applying overlays: " + categoryToPackage.keySet().stream()
                    .map(key -> key + " -> " + categoryToPackage.get(key)).collect(
                            Collectors.joining(", ")));
        }

        FabricatedOverlay[] fOverlays = null;

        if (mNeedsOverlayCreation) {
            mNeedsOverlayCreation = false;
            fOverlays = new FabricatedOverlay[4];
            int c = 0;
            fOverlays[c++] = mAccentOverlay;
            fOverlays[c++] = mNeutralOverlay;
            fOverlays[c++] = mDynamicOverlay;
            fOverlays[c++] = mShapeOverlay;
        }

        mThemeManager.applyCurrentUserOverlays(categoryToPackage, fOverlays, currentUser,
                managedProfiles, onCompleteCallback);

    }

    /** Monet color generation runs when the feature exists and Monet is the chosen palette. */
    private boolean useMonetEngine() {
        if (!mIsMonetEnabled) {
            return false;
        }
        return !AlphaThemeSettings.read(mContext.getContentResolver(),
                mUserTracker.getUserId()).alphaPalette;
    }

    @ThemeStyle.Type
    private int fetchThemeStyleFromSetting() {
        // Allow-list of Style objects that can be created from a setting string, i.e. can be
        // used as a system-wide theme.
        // - Content intentionally excluded, intended for media player, not system-wide
        @ThemeStyle.Type List<Integer> validStyles = new ArrayList<>(
                Arrays.asList(ThemeStyle.EXPRESSIVE,
                        ThemeStyle.SPRITZ, ThemeStyle.TONAL_SPOT, ThemeStyle.FRUIT_SALAD,
                        ThemeStyle.RAINBOW, ThemeStyle.VIBRANT,
                        ThemeStyle.MONOCHROMATIC));

        @ThemeStyle.Type int style = mThemeStyle;
        final String overlayPackageJson = mSecureSettings.getStringForUser(
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES,
                mUserTracker.getUserId());
        if (!TextUtils.isEmpty(overlayPackageJson)) {
            try {
                JSONObject object = new JSONObject(overlayPackageJson);
                style = ThemeStyle.valueOf(
                        object.getString(OVERLAY_CATEGORY_THEME_STYLE));
                if (!validStyles.contains(style)) {
                    style = ThemeStyle.TONAL_SPOT;
                }
            } catch (JSONException | IllegalArgumentException e) {
                Log.i(TAG, "Failed to parse THEME_CUSTOMIZATION_OVERLAY_PACKAGES.", e);
                style = ThemeStyle.TONAL_SPOT;
            }
        }
        return style;
    }

    protected Pair<Integer, String> getHardwareColorSetting() {
        String deviceColorProperty = "ro.boot.hardware.color";

        String[] themeData = mResources.getStringArray(
                com.android.internal.R.array.theming_defaults);

        // Color can be hex (`#FF0000`) or `home_wallpaper`
        Map<String, Pair<Integer, String>> themeMap = new HashMap<>();

        // extract all theme settings
        for (String themeEntry : themeData) {
            String[] themeComponents = themeEntry.split("\\|");
            if (themeComponents.length != 3) continue;
            themeMap.put(themeComponents[0],
                    new Pair<>(ThemeStyle.valueOf(themeComponents[1]), themeComponents[2]));
        }

        Pair<Integer, String> fallbackTheme = themeMap.get("*");
        if (fallbackTheme == null) {
            Log.d(TAG, "Theming wildcard not found. Fallback to TONAL_SPOT|" + COLOR_SOURCE_HOME);
            fallbackTheme = new Pair<>(ThemeStyle.TONAL_SPOT, COLOR_SOURCE_HOME);
        }

        String deviceColorPropertyValue = mSystemPropertiesHelper.get(deviceColorProperty);
        Pair<Integer, String> styleAndSource = themeMap.get(deviceColorPropertyValue);
        if (styleAndSource == null) {
            Log.d(TAG, "Sysprop `" + deviceColorProperty + "` of value '" + deviceColorPropertyValue
                    + "' not found in theming_defaults: " + Arrays.toString(themeData));
            styleAndSource = fallbackTheme;
        }

        return styleAndSource;
    }

    record HardwareDefaultSetting(Color seedColor, @ThemeStyle.Type int style, String colorSource) {
    }

    @VisibleForTesting
    protected HardwareDefaultSetting getThemeSettingsDefaults() {

        Pair<Integer, String> styleAndSource = getHardwareColorSetting();

        // Last fallback color
        Color defaultSeedColor = Color.valueOf(GOOGLE_BLUE);

        // defaultColor will come from wallpaper or be parsed from a string
        boolean isWallpaper = styleAndSource.second.equals(COLOR_SOURCE_HOME);

        if (isWallpaper) {
            WallpaperColors wallpaperColors = getWallpaperColors();

            if (wallpaperColors != null) {
                defaultSeedColor = wallpaperColors.getPrimaryColor();
            }

            Log.d(TAG, "Default seed color read from home wallpaper: " + Integer.toHexString(
                    defaultSeedColor.toArgb()));
        } else {
            try {
                defaultSeedColor = Color.valueOf(Color.parseColor(styleAndSource.second));
                Log.d(TAG, "Default seed color read from resource: " + Integer.toHexString(
                        defaultSeedColor.toArgb()));
            } catch (IllegalArgumentException e) {
                Log.e(TAG, "Error parsing color: " + styleAndSource.second, e);
                // defaultSeedColor remains unchanged in this case
            }
        }

        return new HardwareDefaultSetting(defaultSeedColor, styleAndSource.first,
                isWallpaper ? COLOR_SOURCE_HOME : COLOR_SOURCE_PRESET);
    }

    /**
     * Returns whether the cached wallpaper colors need to be updated based on which screen was
     * updated. Wallpaper colors only need update if the home wallpaper changes.
     *
     * @param which {@link WallpaperManager} flag representing which screen is updated
     * @return true if the system's cached wallpaper colors need to be updated
     */
    private boolean wallpaperColorsNeedUpdate(int which) {
        return (which & WALLPAPER_COLORS_SOURCE) != 0;
    }

    private WallpaperColors getWallpaperColors() {
        return mWallpaperManager.getWallpaperColors(WALLPAPER_COLORS_SOURCE);
    }

    @Override
    public void dump(@NonNull PrintWriter pw, @NonNull String[] args) {
        pw.println("mSystemColors=" + mCurrentColors);
        pw.println("mMainWallpaperColor=" + Integer.toHexString(mMainWallpaperColor));
        pw.println("mContrast=" + mContrast);
        pw.println("mAccentOverlay=" + mAccentOverlay);
        pw.println("mNeutralOverlay=" + mNeutralOverlay);
        pw.println("mDynamicOverlay=" + mDynamicOverlay);
        pw.println("mShapeOverlay=" + mShapeOverlay);
        pw.println("mIsMonetEnabled=" + mIsMonetEnabled);
        pw.println("useMonetEngine=" + useMonetEngine());
        pw.println("mColorScheme=" + mColorScheme);
        pw.println("mNeedsOverlayCreation=" + mNeedsOverlayCreation);
        pw.println("mAcceptColorEvents=" + mAcceptColorEvents);
        pw.println("mDeferredThemeEvaluation=" + mDeferredThemeEvaluation);
        pw.println("mThemeStyle=" + mThemeStyle);
    }
}
