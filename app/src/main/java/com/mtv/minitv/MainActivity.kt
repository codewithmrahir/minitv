package com.mtv.minitv

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.android.volley.DefaultRetryPolicy
import com.android.volley.NetworkResponse
import com.android.volley.Request
import com.android.volley.RequestQueue
import com.android.volley.Response
import com.android.volley.toolbox.HttpHeaderParser
import com.android.volley.toolbox.StringRequest
import com.android.volley.toolbox.Volley
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.mtv.minitv.data.AppBackendRepository
import com.mtv.minitv.data.AppSettings
import com.mtv.minitv.data.BlockedDevice
import com.mtv.minitv.data.CustomPinnedChannel
import com.mtv.minitv.data.Playlist
import com.mtv.minitv.data.UserSubscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt


@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    private lateinit var rvChannels: RecyclerView
    private lateinit var swipeRefreshLayout: SwipeRefreshLayout
    private lateinit var adapter: ChannelAdapter
    private lateinit var etSearch: EditText
    private lateinit var btnSearch: ImageView
    private lateinit var btnMenu: ImageView
    private lateinit var noticeTickerContainer: View
    private lateinit var vNoticeLiveDot: View
    private lateinit var tvAdminNotice: NewsTickerView
    private lateinit var headerBrandContainer: View
    private var isSearchOpen = false

    // Slide-In Navigation Drawer Elements
    private lateinit var drawerOverlayRoot: FrameLayout
    private lateinit var drawerScrim: View
    private lateinit var drawerPanel: LinearLayout
    private lateinit var tvDrawerWelcomeTitle: TextView
    private lateinit var tvDrawerMemberStatus: TextView
    private lateinit var menuItemHomeFeed: LinearLayout
    private lateinit var menuItemFavorites: LinearLayout
    private lateinit var menuItemAboutApp: LinearLayout
    private lateinit var menuItemTelegram: LinearLayout
    private lateinit var menuItemLogout: LinearLayout
    private lateinit var tvDrawerVersion: TextView
    private var isDrawerOpen = false
    private val favoriteChannelKeys = LinkedHashSet<String>()
    private var hasSyncedCloudFavoritesForUid: String? = null
    private var pendingFavoriteWrites = 0
    private var handledDpadLongPress = false

    private lateinit var backendRepository: AppBackendRepository
    private lateinit var credentialManager: CredentialManager
    @Suppress("DEPRECATION")
    private var legacyGoogleSignInClient: GoogleSignInClient? = null
    private val firebaseAuth: FirebaseAuth by lazy { Firebase.auth }
    private var currentFirebaseUser: FirebaseUser? = null
    private var activeListenersUid: String? = null
    private val firestoreListenerJobs = mutableListOf<Job>()
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var currentUserSubscription: UserSubscription? = null
    private var activeBlockEntryState: BlockedDevice? = null
    private var currentPlaylists: List<Playlist> = emptyList()
    private var currentCustomPinnedChannels: List<CustomPinnedChannel> = emptyList()
    private var fetchedFeedChannels: List<Channel> = emptyList()
    private var lastActiveFeedSourceSignature: String = ""
    private var currentSettings: AppSettings = AppSettings()
    private var isGoogleSignInLoading = false

    @Suppress("DEPRECATION")
    private val legacyGoogleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        handleLegacyGoogleSignInResult(result.data)
    }

    // Sign-In Overlay Elements (Google Sign-In for Registered Users)
    private lateinit var overlayCustomSignIn: ScrollView
    private lateinit var cardCustomSignIn: LinearLayout
    private lateinit var tvSignInError: TextView
    private lateinit var btnCustomSignIn: Button

    // Player Elements
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private lateinit var rootLayout: LinearLayout
    private lateinit var playerContainer: RelativeLayout
    private lateinit var playerView: PlayerView
    private lateinit var playerTopOverlay: RelativeLayout
    private lateinit var playerBottomOverlay: RelativeLayout
    private lateinit var btnAudio: TextView
    private lateinit var btnQuality: TextView
    private lateinit var btnClosePlayer: ImageView
    private lateinit var btnLock: ImageView
    private lateinit var btnPlayPause: ImageView
    private lateinit var btnFullscreen: ImageView
    private lateinit var btnAspectRatio: ImageView
    private lateinit var headerLayout: RelativeLayout
    private lateinit var categoryScrollView: HorizontalScrollView
    private lateinit var categoryContainer: LinearLayout
    private lateinit var splashOverlay: RelativeLayout
    private lateinit var ivSplashLogo: ImageView
    private lateinit var splashFooter: LinearLayout
    private lateinit var tvSplashBrand: TextView
    private lateinit var gestureIndicator: LinearLayout
    private lateinit var ivGestureIcon: ImageView
    private lateinit var tvGestureValue: TextView
    private lateinit var pbGestureLevel: ProgressBar

    private var isFullscreen = false
    private var isScreenLocked = false
    private var areControlsVisible = true
    private var isUserPaused = false
    private var currentResizeModeIndex = 0
    private var selectedCategory = "All"

    private var currentSelectedChannel: Channel? = null
    private var currentServerIndex: Int = 0
    private var selectedQualityLabel: String = "Auto"
    private var selectedAudioOverrideKey: String? = null
    private var hasAutoAppliedHindiForCurrentStream: Boolean = false

    private val hideHandler = Handler(Looper.getMainLooper())
    private val hideControlsRunnable = Runnable {
        if (!isScreenLocked && areControlsVisible && playerContainer.visibility == View.VISIBLE) {
            fadeOutControls()
        }
    }

    private val hideLockRunnable = Runnable {
        if (isScreenLocked) {
            btnLock.animate().cancel()
            btnLock.animate().alpha(0f).setDuration(250).withEndAction {
                if (isScreenLocked) {
                    btnLock.visibility = View.GONE
                }
            }.start()
        }
    }

    private val hideGestureRunnable = Runnable {
        if (::gestureIndicator.isInitialized && gestureIndicator.visibility == View.VISIBLE) {
            gestureIndicator.animate()
                .alpha(0f)
                .setDuration(200)
                .withEndAction {
                    gestureIndicator.visibility = View.GONE
                    gestureIndicator.alpha = 1f
                }
                .start()
        }
    }

    private val allChannels = ArrayList<Channel>()
    private val displayedList = ArrayList<Channel>()
    private val drawableIdCache = HashMap<String, Int>()
    private val parseExecutor = Executors.newSingleThreadExecutor()
    private var requestQueue: RequestQueue? = null
    @Volatile
    private var lastAppliedFeedSignature: String = ""
    private var updateDialog: AlertDialog? = null
    private var isShowingAdminPushUpdateDialog: Boolean = false
    private var activeAdminUpdateSignature: String = ""
    private var dismissedAdminUpdateVersionCode: Long = -1L
    private var isSplashFinished = false
    private var pendingShowUpdateAfterSplash: (() -> Unit)? = null
    private var splashRunnable: Runnable? = null
    private val expiryHandler = Handler(Looper.getMainLooper())
    private var expiryRunnable: Runnable? = null
    private var scheduledExpireAtMillis: Long? = null
    private var pendingExpiredShowAction: (() -> Unit)? = null
    private var retriedCurrentChannelOnAuthError: Boolean = false
    private val triedUasForCurrentServer = HashSet<String>()
    private val triedMimesForCurrentServer = HashSet<String>()
    private var lastFocusedChannelPosition: Int = RecyclerView.NO_POSITION
    private var lastFocusedChannelId: String = ""
    private var lastFocusedChannelName: String = ""
    private var hasCachedChannelsOnLaunch: Boolean = false
    private var isInitialFeedFetchRunning: Boolean = false

    private fun isRunningOnTV(): Boolean {
        return try {
            val uiModeManager =
                getSystemService(Context.UI_MODE_SERVICE) as? android.app.UiModeManager
            uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
        } catch (e: Exception) {
            false
        }
    }

    private fun View.applyTvFocusEffect(scaleFactor: Float = 1.1f) {
        this.isFocusable = true
        this.isFocusableInTouchMode = false
        this.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                v.animate().scaleX(scaleFactor).scaleY(scaleFactor).setDuration(150).start()
            } else {
                v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(150).start()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashScreenView ->
                splashScreenView.remove()
            }
        }
        super.onCreate(savedInstanceState)

        // Edge-to-Edge enable karein
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Status bar & Navigation bar ko fully transparent karein
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        // Android 10+ (Q) par system ka grey/white contrast shade hatayein
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        // Android TV detection
        if (isRunningOnTV()) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        setContentView(R.layout.activity_main)

        backendRepository = AppBackendRepository(applicationContext)
        credentialManager = CredentialManager.create(this)
        currentFirebaseUser = firebaseAuth.currentUser

        initViews()
        loadFavoriteChannels()
        setupCustomSignInViews()
        setupSystemWindowInsets()
        setupSplashScreen()
        setupCategories()
        setupTopBarActions()
        setupRecyclerView()
        initializePlayer()
        setupPlayerActions()
        setupBackPressHandler()
        setupCustomAuthAndSync()

        // Cached channels / active playlists load karein & update popup check karein
        fetchChannelsGist()
        checkAppUpdate()
    }

    private fun initViews() {
        rootLayout = findViewById(R.id.rootLayout)
        overlayCustomSignIn = findViewById(R.id.overlayCustomSignIn)
        cardCustomSignIn = findViewById(R.id.cardCustomSignIn)
        tvSignInError = findViewById(R.id.tvSignInError)
        btnCustomSignIn = findViewById(R.id.btnCustomSignIn)
        splashOverlay = findViewById(R.id.splashOverlay)
        ivSplashLogo = findViewById(R.id.ivSplashLogo)
        splashFooter = findViewById(R.id.splashFooter)
        tvSplashBrand = findViewById(R.id.tvSplashBrand)
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout)
        rvChannels = findViewById(R.id.rvChannels)
        headerBrandContainer = findViewById(R.id.headerBrandContainer)
        etSearch = findViewById(R.id.etSearch)
        btnSearch = findViewById(R.id.btnSearch)
        btnMenu = findViewById(R.id.btnMenu)
        noticeTickerContainer = findViewById(R.id.noticeTickerContainer)
        vNoticeLiveDot = findViewById(R.id.vNoticeLiveDot)
        tvAdminNotice = findViewById(R.id.tvAdminNotice)
        headerLayout = findViewById(R.id.headerLayout)
        categoryScrollView = findViewById(R.id.categoryScrollView)
        categoryContainer = findViewById(R.id.categoryContainer)

        drawerOverlayRoot = findViewById(R.id.drawerOverlayRoot)
        drawerScrim = findViewById(R.id.drawerScrim)
        drawerPanel = findViewById(R.id.drawerPanel)
        tvDrawerWelcomeTitle = findViewById(R.id.tvDrawerWelcomeTitle)
        tvDrawerMemberStatus = findViewById(R.id.tvDrawerMemberStatus)
        menuItemHomeFeed = findViewById(R.id.menuItemHomeFeed)
        menuItemFavorites = findViewById(R.id.menuItemFavorites)
        menuItemAboutApp = findViewById(R.id.menuItemAboutApp)
        menuItemTelegram = findViewById(R.id.menuItemTelegram)
        menuItemLogout = findViewById(R.id.menuItemLogout)
        tvDrawerVersion = findViewById(R.id.tvDrawerVersion)

        swipeRefreshLayout.setProgressBackgroundColorSchemeColor(Color.parseColor("#1A2432"))
        swipeRefreshLayout.setColorSchemeColors(
            Color.parseColor("#38BDF8"),
            Color.parseColor("#00B4FF")
        )
        swipeRefreshLayout.setOnRefreshListener {
            refreshHomeFeed(isManual = true)
        }

        playerContainer = findViewById(R.id.playerContainer)
        playerView = findViewById(R.id.playerView)
        playerTopOverlay = findViewById(R.id.playerTopOverlay)
        playerBottomOverlay = findViewById(R.id.playerBottomOverlay)
        btnAudio = findViewById(R.id.btnAudio)
        btnQuality = findViewById(R.id.btnQuality)
        btnClosePlayer = findViewById(R.id.btnClosePlayer)
        btnLock = findViewById(R.id.btnLock)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        btnAspectRatio = findViewById(R.id.btnAspectRatio)
        gestureIndicator = findViewById(R.id.gestureIndicator)
        ivGestureIcon = findViewById(R.id.ivGestureIcon)
        tvGestureValue = findViewById(R.id.tvGestureValue)
        pbGestureLevel = findViewById(R.id.pbGestureLevel)

        btnMenu.applyTvFocusEffect(1.15f)
        btnSearch.applyTvFocusEffect(1.15f)
        menuItemHomeFeed.applyTvFocusEffect(1.03f)
        menuItemFavorites.applyTvFocusEffect(1.03f)
        menuItemAboutApp.applyTvFocusEffect(1.03f)
        menuItemTelegram.applyTvFocusEffect(1.03f)
        menuItemLogout.applyTvFocusEffect(1.03f)
        btnAudio.applyTvFocusEffect(1.08f)
        btnQuality.applyTvFocusEffect(1.08f)
        btnClosePlayer.applyTvFocusEffect(1.15f)
        btnLock.applyTvFocusEffect(1.15f)
        btnPlayPause.applyTvFocusEffect(1.15f)
        btnAspectRatio.applyTvFocusEffect(1.15f)
        btnFullscreen.applyTvFocusEffect(1.15f)

        val versionLabel = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        tvDrawerVersion.text = "MiniTv • v$versionLabel"
    }

    private fun setupCategories() {
        val dynamicCategories = LinkedHashSet<String>()
        for (channel in allChannels) {
            val cat = channel.category.trim()
            if (cat.isNotEmpty() &&
                !cat.equals(CATEGORY_ALL, ignoreCase = true) &&
                !cat.equals(CATEGORY_FAVORITE, ignoreCase = true) &&
                !cat.equals("Favorites", ignoreCase = true)
            ) {
                dynamicCategories.add(cat)
            }
        }

        categoryContainer.removeAllViews()
        if (allChannels.isEmpty()) {
            selectedCategory = CATEGORY_ALL
            categoryScrollView.visibility = View.GONE
            return
        }

        if (!isFullscreen) {
            categoryScrollView.visibility = View.VISIBLE
        }

        val categories = ArrayList<String>(dynamicCategories.size + 2)
        categories.add(CATEGORY_ALL)
        categories.add(CATEGORY_FAVORITE)
        categories.addAll(dynamicCategories)

        if (categories.none { it.equals(selectedCategory, ignoreCase = true) }) {
            selectedCategory = CATEGORY_ALL
        }

        for (cat in categories) {
            val tvCategory = TextView(this).apply {
                text = cat
                tag = cat
                textSize = 13f
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.tv_pill_focus_bg)
                setPadding(36, 14, 36, 14)
                isSelected = cat.equals(selectedCategory, ignoreCase = true)
                applyTvFocusEffect(1.08f)

                val params = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(10, 0, 10, 0)
                }
                layoutParams = params

                setOnClickListener {
                    selectCategory(cat, showEmptyFavoriteHint = true)
                }
            }
            categoryContainer.addView(tvCategory)
        }
    }

    private fun selectCategory(category: String, showEmptyFavoriteHint: Boolean = false) {
        selectedCategory = category
        var selectedPillView: View? = null
        for (i in 0 until categoryContainer.childCount) {
            val child = categoryContainer.getChildAt(i)
            val pillCat = child.tag as? String
            val match = pillCat != null && pillCat.equals(category, ignoreCase = true)
            child.isSelected = match
            if (match) {
                selectedPillView = child
            }
        }
        selectedPillView?.let { pill ->
            categoryScrollView.post {
                val scrollX = (pill.left - (categoryScrollView.width - pill.width) / 2).coerceAtLeast(0)
                categoryScrollView.smoothScrollTo(scrollX, 0)
            }
        }
        filterChannels(etSearch.text.toString())
        if (showEmptyFavoriteHint &&
            category.equals(CATEGORY_FAVORITE, ignoreCase = true) &&
            displayedList.isEmpty() &&
            etSearch.text.isNullOrBlank()
        ) {
            Toast.makeText(
                this,
                "No favorite channels yet. Long press any channel to add.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun normalizeFavoriteKey(raw: String): String {
        return raw.trim()
            .lowercase(Locale.US)
            .replace("&", "and")
            .replace(Regex("[^\\p{L}\\p{N}]+"), "")
            .take(100)
    }

    private fun channelFavoriteKey(channel: Channel): String {
        val byName = normalizeFavoriteKey(channel.name)
        return if (byName.isNotEmpty()) byName else normalizeFavoriteKey(channel.id)
    }

    private fun favoritePrefsKeyForUid(uid: String?): String {
        val cleanUid = uid?.trim().orEmpty()
        return if (cleanUid.isNotEmpty()) {
            "${KEY_FAVORITE_CHANNELS_V2}_$cleanUid"
        } else {
            KEY_FAVORITE_CHANNELS_V2
        }
    }

    private fun loadFavoriteChannels(uid: String? = firebaseAuth.currentUser?.uid) {
        favoriteChannelKeys.clear()
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isEmpty()) {
            if (::adapter.isInitialized) {
                adapter.setFavoriteKeys(favoriteChannelKeys)
            }
            return
        }
        val prefs = getSharedPreferences(PREFS_FAVORITES, Context.MODE_PRIVATE)
        val saved = prefs.getStringSet(favoritePrefsKeyForUid(cleanUid), emptySet()).orEmpty()
        saved.map { normalizeFavoriteKey(it) }
            .filter { it.isNotEmpty() }
            .forEach { favoriteChannelKeys.add(it) }
        if (::adapter.isInitialized) {
            adapter.setFavoriteKeys(favoriteChannelKeys)
        }
    }

    private fun saveFavoriteChannelsLocally(uid: String? = firebaseAuth.currentUser?.uid) {
        val cleanUid = uid?.trim().orEmpty()
        if (cleanUid.isEmpty()) return
        val prefs = getSharedPreferences(PREFS_FAVORITES, Context.MODE_PRIVATE)
        prefs.edit()
            .putStringSet(favoritePrefsKeyForUid(cleanUid), HashSet(favoriteChannelKeys))
            .apply()
    }

    private fun pushFavoritesToCloud(snapshotKeys: List<String>) {
        if (firebaseAuth.currentUser == null) return
        pendingFavoriteWrites++
        lifecycleScope.launch {
            try {
                val res = backendRepository.saveUserFavorites(snapshotKeys)
                res.onFailure { err ->
                    Log.w("MiniTvSync", "Favorite cloud sync failed: ${err.message}")
                }
            } finally {
                pendingFavoriteWrites = (pendingFavoriteWrites - 1).coerceAtLeast(0)
            }
        }
    }

    private fun applyCloudFavoritesFromSubscription(uid: String, sub: UserSubscription?) {
        if (sub == null) return
        if (pendingFavoriteWrites > 0) return

        val cloudKeys = sub.favoriteChannels
            .map { normalizeFavoriteKey(it) }
            .filter { it.isNotEmpty() }

        val firstSyncForUser = hasSyncedCloudFavoritesForUid != uid
        if (firstSyncForUser) {
            hasSyncedCloudFavoritesForUid = uid
            if (cloudKeys.isEmpty() && favoriteChannelKeys.isNotEmpty()) {
                // Push any locally cached v2 favorites up to cloud on first sync
                pushFavoritesToCloud(favoriteChannelKeys.toList())
                return
            }
        }

        val cloudSet = LinkedHashSet(cloudKeys)
        if (cloudSet != favoriteChannelKeys) {
            favoriteChannelKeys.clear()
            favoriteChannelKeys.addAll(cloudSet)
            saveFavoriteChannelsLocally(uid)
            if (::adapter.isInitialized) {
                adapter.setFavoriteKeys(favoriteChannelKeys)
            }
            if (selectedCategory.equals(CATEGORY_FAVORITE, ignoreCase = true)) {
                filterChannels(etSearch.text.toString())
            }
        }
    }

    private fun toggleChannelFavorite(channel: Channel) {
        val key = channelFavoriteKey(channel)
        if (key.isEmpty()) return
        val added = if (favoriteChannelKeys.contains(key)) {
            favoriteChannelKeys.remove(key)
            false
        } else {
            favoriteChannelKeys.add(key)
            true
        }
        saveFavoriteChannelsLocally()
        pushFavoritesToCloud(favoriteChannelKeys.toList())
        if (::adapter.isInitialized) {
            adapter.setFavoriteKeys(favoriteChannelKeys)
        }
        if (selectedCategory.equals(CATEGORY_FAVORITE, ignoreCase = true)) {
            filterChannels(etSearch.text.toString())
        }
        val message = if (added) {
            "Added ${channel.name} to Favorites"
        } else {
            "Removed ${channel.name} from Favorites"
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun getChannelServers(channel: Channel): List<StreamServer> {
        return if (channel.servers.isNotEmpty()) {
            channel.servers
        } else {
            channel.serverList.map { StreamServer(url = it) }
        }
    }

    private fun playServerAtIndex(index: Int) {
        val channel = currentSelectedChannel ?: return
        val servers = getChannelServers(channel)
        if (index < 0 || index >= servers.size) return

        currentServerIndex = index
        triedUasForCurrentServer.clear()
        triedMimesForCurrentServer.clear()
        playStream(servers[currentServerIndex], channel)
    }

    @OptIn(UnstableApi::class)
    private fun resetQualityToAuto() {
        selectedQualityLabel = "Auto"
        btnQuality.text = "Quality: Auto"
        trackSelector?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .clearVideoSizeConstraints()
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun applyDefaultQualityFromAdmin() {
        val raw = currentSettings.playerDefaultQuality.trim()
        val height = raw.removeSuffix("p").removeSuffix("P").toIntOrNull()
        if (height == null || raw.equals("Auto", ignoreCase = true) || height <= 0) {
            resetQualityToAuto()
            return
        }
        selectedQualityLabel = "${height}p"
        btnQuality.text = "Quality: $selectedQualityLabel"
        trackSelector?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .setMaxVideoSize(Int.MAX_VALUE, height)
            )
        }
    }

    private data class QualityOption(
        val label: String,
        val height: Int,
        val override: TrackSelectionOverride? = null,
        val maxHeightCap: Int? = null
    )

    @OptIn(UnstableApi::class)
    private fun showQualityDialog() {
        val selector = trackSelector ?: return
        val exo = player ?: return

        hideHandler.removeCallbacks(hideControlsRunnable)

        val options = ArrayList<QualityOption>()
        options.add(QualityOption(label = "Auto (Adaptive)", height = Int.MAX_VALUE))

        val seenHeights = HashMap<Int, Pair<Int, QualityOption>>()
        val trackGroups = exo.currentTracks.groups
        for (group in trackGroups) {
            if (group.type == C.TRACK_TYPE_VIDEO) {
                for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    val h = format.height
                    if (h > 0) {
                        val bitrate = format.bitrate
                        val existing = seenHeights[h]
                        if (existing == null || bitrate > existing.first) {
                            val tag = when {
                                h >= 2160 -> "4K"
                                h >= 1080 -> "FHD"
                                h >= 720 -> "HD"
                                else -> "SD"
                            }
                            val option = QualityOption(
                                label = "${h}p ($tag)",
                                height = h,
                                override = TrackSelectionOverride(group.mediaTrackGroup, i)
                            )
                            seenHeights[h] = bitrate to option
                        }
                    }
                }
            }
        }

        if (seenHeights.size > 1) {
            options.addAll(seenHeights.values.map { it.second }.sortedByDescending { it.height })
        } else {
            for (presetHeight in listOf(1080, 720, 480, 360, 240)) {
                val tag = when {
                    presetHeight >= 1080 -> "FHD"
                    presetHeight >= 720 -> "HD"
                    else -> "SD"
                }
                options.add(
                    QualityOption(
                        label = "${presetHeight}p ($tag)",
                        height = presetHeight,
                        maxHeightCap = presetHeight
                    )
                )
            }
        }

        val labels = options.map { it.label }.toTypedArray()
        val checkedIndex = options.indexOfFirst {
            if (selectedQualityLabel == "Auto") {
                it.override == null && it.maxHeightCap == null
            } else {
                "${it.height}p" == selectedQualityLabel
            }
        }.coerceAtLeast(0)

        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("Video Quality")
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options[which]
                if (chosen.override != null) {
                    selector.setParameters(
                        selector.buildUponParameters()
                            .clearVideoSizeConstraints()
                            .setOverrideForType(chosen.override)
                    )
                    selectedQualityLabel = "${chosen.height}p"
                } else if (chosen.maxHeightCap != null) {
                    selector.setParameters(
                        selector.buildUponParameters()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setMaxVideoSize(Int.MAX_VALUE, chosen.maxHeightCap)
                    )
                    selectedQualityLabel = "${chosen.maxHeightCap}p"
                } else {
                    resetQualityToAuto()
                }
                btnQuality.text = "Quality: $selectedQualityLabel"
                Toast.makeText(this, "Quality: $selectedQualityLabel", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                restartAutoHideTimer()
            }
            .setOnCancelListener {
                restartAutoHideTimer()
            }
            .show()
    }

    private data class AudioTrackOption(
        val key: String,
        val label: String,
        val shortLabel: String,
        val override: TrackSelectionOverride? = null,
        val isSelected: Boolean = false,
        val isHindi: Boolean = false
    )

    private fun isHindiAudioFormat(format: Format): Boolean {
        val lang = format.language?.trim()?.lowercase(Locale.US)?.replace('_', '-').orEmpty()
        if (lang == "hi" || lang == "hin" || lang.startsWith("hi-") || lang.startsWith("hin-")) {
            return true
        }
        val label = format.label?.trim()?.lowercase(Locale.US).orEmpty()
        if (label.contains("hindi") || label.contains("हिन्दी") || label.contains("हिंदी")) {
            return true
        }
        val id = format.id?.trim()?.lowercase(Locale.US).orEmpty()
        return id == "hi" || id == "hin" || id.contains("hindi")
    }

    @OptIn(UnstableApi::class)
    private fun resetAudioToAuto() {
        selectedAudioOverrideKey = null
        hasAutoAppliedHindiForCurrentStream = false
        if (::btnAudio.isInitialized) {
            btnAudio.text = "Audio: Auto"
        }
        trackSelector?.let { selector ->
            selector.setParameters(
                selector.buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                    .setPreferredAudioLanguages("hi", "hin", "hi-IN")
            )
        }
    }

    private fun resolveLanguageDisplayName(rawLang: String?): String {
        val code = rawLang?.trim().orEmpty()
        if (code.isEmpty() ||
            code.equals("und", ignoreCase = true) ||
            code.equals("unknown", ignoreCase = true) ||
            code.equals(C.LANGUAGE_UNDETERMINED, ignoreCase = true)
        ) {
            return ""
        }
        val normalized = code.lowercase(Locale.US)
        val mapped = when (normalized) {
            "hi", "hin" -> "Hindi"
            "en", "eng" -> "English"
            "ta", "tam" -> "Tamil"
            "te", "tel" -> "Telugu"
            "kn", "kan" -> "Kannada"
            "ml", "mal" -> "Malayalam"
            "bn", "ben" -> "Bengali"
            "mr", "mar" -> "Marathi"
            "gu", "guj" -> "Gujarati"
            "pa", "pan" -> "Punjabi"
            "ur", "urd" -> "Urdu"
            "or", "ori", "ory" -> "Odia"
            "as", "asm" -> "Assamese"
            "bho" -> "Bhojpuri"
            else -> {
                val locale = Locale.forLanguageTag(code.replace('_', '-'))
                val display = locale.getDisplayLanguage(Locale.ENGLISH).trim()
                if (display.isNotEmpty() && !display.equals(code, ignoreCase = true)) {
                    display.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
                } else {
                    code.uppercase(Locale.US)
                }
            }
        }
        return mapped
    }

    private fun formatAudioTrackLabels(format: Format, trackNumber: Int): Pair<String, String> {
        val langName = resolveLanguageDisplayName(format.language)
        val rawLabel = format.label?.trim().orEmpty()
        val baseName = when {
            rawLabel.isNotEmpty() && langName.isNotEmpty() && !rawLabel.contains(langName, ignoreCase = true) ->
                "$langName • $rawLabel"
            rawLabel.isNotEmpty() -> rawLabel
            langName.isNotEmpty() -> langName
            else -> "Track $trackNumber"
        }
        val shortName = when {
            langName.isNotEmpty() -> langName
            rawLabel.isNotEmpty() -> rawLabel.take(12)
            else -> "Track $trackNumber"
        }

        val extras = ArrayList<String>(2)
        when {
            format.channelCount >= 6 -> extras.add("5.1")
            format.channelCount == 2 -> extras.add("Stereo")
            format.channelCount == 1 -> extras.add("Mono")
        }
        val mime = format.sampleMimeType.orEmpty().lowercase(Locale.US)
        when {
            mime.contains("eac3") -> extras.add("Dolby Digital+")
            mime.contains("ac3") -> extras.add("Dolby")
        }
        if (extras.isEmpty() && format.bitrate > 0) {
            extras.add("${format.bitrate / 1000} kbps")
        }
        val fullLabel = if (extras.isNotEmpty()) {
            "$baseName (${extras.joinToString(" • ")})"
        } else {
            baseName
        }
        return fullLabel to shortName
    }

    @OptIn(UnstableApi::class)
    private fun collectAudioTrackOptions(tracks: Tracks): List<AudioTrackOption> {
        val list = ArrayList<AudioTrackOption>()
        var trackIndex = 0
        for ((groupIndex, group) in tracks.groups.withIndex()) {
            if (group.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                trackIndex++
                val format = group.getTrackFormat(i)
                val (fullLabel, shortLabel) = formatAudioTrackLabels(format, trackIndex)
                val key = "${groupIndex}_${i}_${format.id.orEmpty()}"
                list.add(
                    AudioTrackOption(
                        key = key,
                        label = fullLabel,
                        shortLabel = shortLabel,
                        override = TrackSelectionOverride(group.mediaTrackGroup, i),
                        isSelected = group.isTrackSelected(i),
                        isHindi = isHindiAudioFormat(format)
                    )
                )
            }
        }
        return list
    }

    @OptIn(UnstableApi::class)
    private fun autoSelectHindiAudioIfAvailable(tracks: Tracks) {
        if (selectedAudioOverrideKey != null || hasAutoAppliedHindiForCurrentStream) return
        val selector = trackSelector ?: return
        val audioTracks = collectAudioTrackOptions(tracks)
        if (audioTracks.isEmpty()) return

        hasAutoAppliedHindiForCurrentStream = true
        if (audioTracks.size <= 1) return

        val alreadyHindi = audioTracks.any { it.isSelected && it.isHindi }
        if (alreadyHindi) return

        val hindiTrack = audioTracks.firstOrNull { it.isHindi && it.override != null } ?: return
        selector.setParameters(
            selector.buildUponParameters()
                .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                .setOverrideForType(hindiTrack.override!!)
        )
        if (::btnAudio.isInitialized) {
            btnAudio.text = "Audio: ${hindiTrack.shortLabel}"
        }
    }

    @OptIn(UnstableApi::class)
    private fun updateAudioButtonFromTracks(tracks: Tracks) {
        if (!::btnAudio.isInitialized) return
        val audioTracks = collectAudioTrackOptions(tracks)
        val activeTrack = audioTracks.firstOrNull { it.isSelected }
        btnAudio.text = when {
            activeTrack != null -> "Audio: ${activeTrack.shortLabel}"
            else -> "Audio: Auto"
        }
    }

    @OptIn(UnstableApi::class)
    private fun showAudioDialog() {
        val selector = trackSelector ?: return
        val exo = player ?: return

        hideHandler.removeCallbacks(hideControlsRunnable)

        val trackOptions = collectAudioTrackOptions(exo.currentTracks)
        if (trackOptions.isEmpty()) {
            Toast.makeText(this, "No audio tracks detected yet", Toast.LENGTH_SHORT).show()
            restartAutoHideTimer()
            return
        }

        val options = ArrayList<AudioTrackOption>(trackOptions.size + 1)
        options.add(
            AudioTrackOption(
                key = "AUTO",
                label = "Auto (Hindi Preferred)",
                shortLabel = "Auto",
                override = null,
                isSelected = selectedAudioOverrideKey == null
            )
        )
        options.addAll(trackOptions)

        val labels = options.map { it.label }.toTypedArray()
        val checkedIndex = when {
            selectedAudioOverrideKey == null -> {
                val activeIdx = options.indexOfFirst { it.override != null && it.isSelected }
                if (activeIdx >= 0 && trackOptions.size > 1) activeIdx else 0
            }
            else -> {
                options.indexOfFirst { it.key == selectedAudioOverrideKey }
                    .takeIf { it >= 0 }
                    ?: options.indexOfFirst { it.override != null && it.isSelected }.coerceAtLeast(0)
            }
        }

        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("Audio Track (${trackOptions.size})")
            .setSingleChoiceItems(labels, checkedIndex) { dialog, which ->
                val chosen = options[which]
                if (chosen.override != null) {
                    selectedAudioOverrideKey = chosen.key
                    hasAutoAppliedHindiForCurrentStream = true
                    selector.setParameters(
                        selector.buildUponParameters()
                            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                            .setOverrideForType(chosen.override)
                    )
                    btnAudio.text = "Audio: ${chosen.shortLabel}"
                    Toast.makeText(this, "Audio: ${chosen.label}", Toast.LENGTH_SHORT).show()
                } else {
                    resetAudioToAuto()
                    autoSelectHindiAudioIfAvailable(exo.currentTracks)
                    updateAudioButtonFromTracks(exo.currentTracks)
                    Toast.makeText(this, "Audio: Auto (Hindi Preferred)", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
                restartAutoHideTimer()
            }
            .setOnCancelListener {
                restartAutoHideTimer()
            }
            .show()
    }

    private fun setupSystemWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            // Sirf top padding dein (taaki header status bar me na ghuse), bottom hamesha 0 rakhein
            if (!isFullscreen) {
                rootLayout.setPadding(0, statusBarInsets.top, 0, 0)
            } else {
                rootLayout.setPadding(0, 0, 0, 0)
            }
            splashOverlay.setPadding(0, 0, 0, navBarInsets.bottom)
            if (::drawerPanel.isInitialized) {
                drawerPanel.setPadding(0, statusBarInsets.top, 0, navBarInsets.bottom)
            }
            insets
        }
    }

    private fun setupSplashScreen() {
        tvSplashBrand.post {
            val width = tvSplashBrand.paint.measureText(tvSplashBrand.text.toString()).coerceAtLeast(1f)
            tvSplashBrand.paint.shader = LinearGradient(
                0f, 0f, width, 0f,
                intArrayOf(0xFFFF8A00.toInt(), 0xFFFF2E63.toInt(), 0xFF00B4FF.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
            tvSplashBrand.invalidate()
        }

        ivSplashLogo.scaleX = 0.92f
        ivSplashLogo.scaleY = 0.92f
        ivSplashLogo.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setDuration(350L)
            .start()

        val runnable = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            splashOverlay.animate()
                .alpha(0f)
                .setDuration(260L)
                .withEndAction {
                    splashOverlay.visibility = View.GONE
                    isSplashFinished = true
                    val pendingUpdate = pendingShowUpdateAfterSplash
                    pendingShowUpdateAfterSplash = null
                    if (pendingUpdate != null) {
                        pendingUpdate.invoke()
                    } else if (overlayCustomSignIn.visibility == View.VISIBLE) {
                        btnCustomSignIn.requestFocus()
                    } else if (isRunningOnTV()) {
                        restoreChannelFocusOrFirst()
                    }
                    triggerHomeAutoRefreshAfterSplash()
                }
                .start()
        }
        splashRunnable = runnable
        hideHandler.postDelayed(runnable, 1200L)
    }

    private fun setupTopBarActions() {
        btnMenu.setOnClickListener {
            openNavigationDrawer()
        }

        btnSearch.setOnClickListener {
            setSearchOpen(!isSearchOpen)
        }

        drawerScrim.setOnClickListener {
            closeNavigationDrawer()
        }

        menuItemHomeFeed.setOnClickListener {
            closeNavigationDrawer {
                if (isSearchOpen) {
                    setSearchOpen(false)
                }
                selectCategory(CATEGORY_ALL)
                rvChannels.scrollToPosition(0)
            }
        }

        menuItemFavorites.setOnClickListener {
            closeNavigationDrawer {
                if (isSearchOpen) {
                    setSearchOpen(false)
                }
                selectCategory(CATEGORY_FAVORITE, showEmptyFavoriteHint = true)
                rvChannels.scrollToPosition(0)
            }
        }

        menuItemAboutApp.setOnClickListener {
            closeNavigationDrawer {
                showAboutAppDialog()
            }
        }

        menuItemTelegram.setOnClickListener {
            closeNavigationDrawer {
                openTelegramChannel()
            }
        }

        menuItemLogout.setOnClickListener {
            closeNavigationDrawer {
                if (currentFirebaseUser == null) {
                    showCustomSignInOverlay()
                } else {
                    showLogoutConfirmDialog()
                }
            }
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterChannels(s.toString())
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                hideKeyboard(etSearch)
                true
            } else {
                false
            }
        }
    }

    private fun openNavigationDrawer() {
        if (!::drawerOverlayRoot.isInitialized || isDrawerOpen) return
        if (isSearchOpen) {
            setSearchOpen(false)
        }
        updateDrawerUiState()
        isDrawerOpen = true
        rootLayout.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        drawerOverlayRoot.visibility = View.VISIBLE
        drawerScrim.animate().cancel()
        drawerPanel.animate().cancel()

        val density = resources.displayMetrics.density
        val startOffset = -(drawerPanel.width.takeIf { it > 0 }?.toFloat() ?: (304f * density))
        drawerPanel.translationX = startOffset
        drawerScrim.alpha = 0f

        drawerScrim.animate()
            .alpha(1f)
            .setDuration(220L)
            .start()

        drawerPanel.animate()
            .translationX(0f)
            .setDuration(240L)
            .withEndAction {
                if (isDrawerOpen) {
                    menuItemHomeFeed.requestFocus()
                }
            }
            .start()
    }

    private fun closeNavigationDrawer(onClosed: (() -> Unit)? = null) {
        if (!::drawerOverlayRoot.isInitialized || !isDrawerOpen) {
            onClosed?.invoke()
            return
        }
        isDrawerOpen = false
        drawerScrim.animate().cancel()
        drawerPanel.animate().cancel()

        val density = resources.displayMetrics.density
        val targetOffset = -(drawerPanel.width.takeIf { it > 0 }?.toFloat() ?: (304f * density))

        drawerScrim.animate()
            .alpha(0f)
            .setDuration(180L)
            .start()

        drawerPanel.animate()
            .translationX(targetOffset)
            .setDuration(200L)
            .withEndAction {
                if (!isDrawerOpen) {
                    drawerOverlayRoot.visibility = View.GONE
                    rootLayout.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
                    if (onClosed != null) {
                        onClosed.invoke()
                    } else if (isRunningOnTV()) {
                        btnMenu.requestFocus()
                    }
                }
            }
            .start()
    }

    private fun updateDrawerUiState() {
        if (!::tvDrawerMemberStatus.isInitialized) return
        val user = currentFirebaseUser
        val accountName = user?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: currentUserSubscription?.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user?.email?.substringBefore("@")?.trim()?.takeIf { it.isNotEmpty() }
            ?: getString(R.string.drawer_welcome_title)
        tvDrawerWelcomeTitle.text = accountName

        when {
            user == null -> {
                tvDrawerMemberStatus.text = "Signed Out"
                tvDrawerMemberStatus.setTextColor(Color.parseColor("#9CA3AF"))
            }
            isDeviceBanned() -> {
                tvDrawerMemberStatus.text = "Account Blocked"
                tvDrawerMemberStatus.setTextColor(Color.parseColor("#F87171"))
            }
            !currentSettings.lockEnabled -> {
                tvDrawerMemberStatus.text = getString(R.string.drawer_status_free)
                tvDrawerMemberStatus.setTextColor(Color.parseColor("#38BDF8"))
            }
            isAccessAllowed() -> {
                tvDrawerMemberStatus.text = getString(R.string.drawer_status_active)
                tvDrawerMemberStatus.setTextColor(Color.parseColor("#34D399"))
            }
            else -> {
                tvDrawerMemberStatus.text = getString(R.string.drawer_status_locked)
                tvDrawerMemberStatus.setTextColor(Color.parseColor("#FBBF24"))
            }
        }
    }

    private fun openTelegramChannel() {
        if (isFinishing || isDestroyed) return
        val configuredUrl = currentSettings.telegramUrl.trim()
        val updateUrl = currentSettings.updateUrl.trim()
        val targetUrl = when {
            configuredUrl.startsWith("http://", ignoreCase = true) ||
                configuredUrl.startsWith("https://", ignoreCase = true) ||
                configuredUrl.startsWith("tg://", ignoreCase = true) -> configuredUrl
            updateUrl.contains("t.me", ignoreCase = true) ||
                updateUrl.contains("telegram.me", ignoreCase = true) -> updateUrl
            else -> ""
        }

        if (targetUrl.isNotEmpty()) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                return
            } catch (_: Exception) {
                Toast.makeText(this, "Unable to open Telegram link.", Toast.LENGTH_SHORT).show()
                return
            }
        }

        // Fallback: launch installed Telegram app or open https://t.me/
        val telegramLaunchIntent =
            packageManager.getLaunchIntentForPackage("org.telegram.messenger")
                ?: packageManager.getLaunchIntentForPackage("org.telegram.messenger.web")
                ?: packageManager.getLaunchIntentForPackage("org.thunderdog.challegram")
        if (telegramLaunchIntent != null) {
            try {
                startActivity(telegramLaunchIntent)
                return
            } catch (_: Exception) {
            }
        }

        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/")))
        } catch (_: Exception) {
            Toast.makeText(this, "Telegram app not installed on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAboutAppDialog() {
        if (isFinishing || isDestroyed) return
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("About MiniTV")
            .setMessage(
                "MiniTV v$versionName\n\n" +
                    "Watch Live TV channels seamlessly on Android Phones and Android TV.\n\n" +
                    "• HD / FHD Quality & Multi-Audio Track Switcher\n" +
                    "• Default Hindi Audio on multi-audio channels\n" +
                    "• Long-press any channel to add or remove Favorites"
            )
            .setPositiveButton("OK", null)
            .show()
    }

    private fun showLogoutConfirmDialog() {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout from MiniTv?")
            .setPositiveButton("Logout") { _, _ ->
                performSignOut()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setSearchOpen(open: Boolean) {
        isSearchOpen = open
        if (open) {
            if (isDrawerOpen) closeNavigationDrawer()
            btnMenu.visibility = View.GONE
            headerBrandContainer.visibility = View.GONE
            etSearch.visibility = View.VISIBLE
            btnSearch.setImageResource(R.drawable.ic_close_search)
            btnSearch.contentDescription = "Close search"
            etSearch.requestFocus()
            showKeyboard(etSearch)
        } else {
            hideKeyboard(etSearch)
            etSearch.visibility = View.GONE
            etSearch.text.clear()
            btnMenu.visibility = View.VISIBLE
            headerBrandContainer.visibility = View.VISIBLE
            btnSearch.setImageResource(android.R.drawable.ic_menu_search)
            btnSearch.contentDescription = "Search"
            filterChannels("")
            if (isRunningOnTV()) {
                restoreChannelFocusOrFirst()
            }
        }
    }

    private fun parseHeaderString(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        if (raw.isBlank()) return map
        val boundaryRegex = Regex(
            """&(?=(?:User-Agent|user-agent|useragent|user_agent|ua|Referer|referer|referrer|Origin|origin|Cookie|cookie|cookies|Authorization|authorization|auth|X-Forwarded-For|x-forwarded-for|Accept|accept|Host|host)\s*[=:])""",
            RegexOption.IGNORE_CASE
        )
        for (line in raw.split('|', '\n')) {
            val parts = line.split(boundaryRegex)
            for (pair in parts) {
                val trimmedPair = pair.trim()
                if (trimmedPair.isEmpty()) continue
                val eqIdx = trimmedPair.indexOf('=')
                val colonIdx = trimmedPair.indexOf(':')
                val splitIdx = when {
                    colonIdx > 0 && (eqIdx == -1 || colonIdx < eqIdx) &&
                        !trimmedPair.substring(0, colonIdx).contains("http", ignoreCase = true) -> colonIdx
                    eqIdx > 0 -> eqIdx
                    else -> -1
                }
                if (splitIdx > 0) {
                    val key = trimmedPair.substring(0, splitIdx).trim()
                    val rawVal = trimmedPair.substring(splitIdx + 1).trim().trim('"', '\'')
                    val value = decodeHeaderValueSafe(key, rawVal)
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        map[key] = value
                    }
                }
            }
        }
        return map
    }

    private fun decodeHeaderValueSafe(key: String, value: String): String {
        if (!value.contains('%')) return value
        val isCookie = key.equals("Cookie", ignoreCase = true) || key.equals("Cookies", ignoreCase = true)
        if (isCookie) {
            val lower = value.lowercase()
            if (!lower.contains("%3d") && !lower.contains("%26") && !lower.contains("%3b")) {
                return value
            }
        }
        return try {
            java.net.URLDecoder.decode(value.replace("+", "%2B"), "UTF-8")
        } catch (_: Exception) {
            value
        }
    }

    private fun showKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        view.postDelayed({
            imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
        }, 100)
    }

    private fun hideKeyboard(view: View) {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun filterChannels(query: String) {
        displayedList.clear()
        val filterPattern = query.lowercase().trim()

        for (channel in allChannels) {
            val matchesCategory = when {
                selectedCategory.equals(CATEGORY_ALL, ignoreCase = true) -> true
                selectedCategory.equals(CATEGORY_FAVORITE, ignoreCase = true) ->
                    favoriteChannelKeys.contains(channelFavoriteKey(channel))
                else -> channel.category.equals(selectedCategory, ignoreCase = true)
            }
            val matchesSearch =
                filterPattern.isEmpty() || channel.name.lowercase().contains(filterPattern)

            if (matchesCategory && matchesSearch) {
                displayedList.add(channel)
            }
        }

        adapter.notifyDataSetChanged()
    }

    private fun setupRecyclerView() {
        val spanCount = if (isRunningOnTV()) 4 else 3
        rvChannels.layoutManager = GridLayoutManager(this, spanCount)
        rvChannels.setHasFixedSize(true)
        rvChannels.setItemViewCacheSize(24)

        adapter = ChannelAdapter(
            channelList = displayedList,
            favoriteKeyProvider = { channelFavoriteKey(it) },
            onChannelClick = { position, selectedChannel ->
                if (!isAccessAllowed()) {
                    showAccessRestrictedDialog(selectedChannel.name)
                } else {
                    onChannelSelected(selectedChannel, position)
                }
            },
            onChannelLongClick = { _, selectedChannel ->
                toggleChannelFavorite(selectedChannel)
            }
        )
        adapter.setFavoriteKeys(favoriteChannelKeys)
        adapter.setChannelsLocked(!isAccessAllowed())
        rvChannels.adapter = adapter
    }

    private fun onChannelSelected(channel: Channel, position: Int = RecyclerView.NO_POSITION) {
        if (!isAccessAllowed()) {
            showAccessRestrictedDialog(channel.name)
            return
        }
        if (position != RecyclerView.NO_POSITION) {
            lastFocusedChannelPosition = position
        }
        lastFocusedChannelId = channel.id
        lastFocusedChannelName = channel.name
        currentSelectedChannel = channel
        currentServerIndex = 0
        retriedCurrentChannelOnAuthError = false
        triedUasForCurrentServer.clear()
        triedMimesForCurrentServer.clear()
        val servers = getChannelServers(channel)
        playerContainer.visibility = View.VISIBLE
        applyDefaultQualityFromAdmin()
        resetAudioToAuto()
        if (isRunningOnTV()) {
            toggleFullscreen(true)
        }
        if (servers.isNotEmpty()) {
            playServerAtIndex(0)
        }
        fadeInControls()
        restartAutoHideTimer()
    }

    @OptIn(UnstableApi::class)
    private fun initializePlayer() {
        val selector = DefaultTrackSelector(this).apply {
            setParameters(
                buildUponParameters()
                    .setPreferredAudioLanguages("hi", "hin", "hi-IN")
            )
        }
        trackSelector = selector
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                15_000,
                50_000,
                2_500,
                5_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        player = ExoPlayer.Builder(this)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .build()
            .also { exoPlayer ->
                playerView.player = exoPlayer

                // Full normal audio on karein
                exoPlayer.volume = 1.0f
                exoPlayer.setWakeMode(C.WAKE_MODE_NETWORK)
                exoPlayer.setHandleAudioBecomingNoisy(true)

                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                            return
                        }

                        val httpCause = findHttpErrorCause(error)
                        val channel = currentSelectedChannel
                        val servers = channel?.let { getChannelServers(it) }.orEmpty()

                        if (currentSettings.playerAutoRetry) {
                            if (channel != null &&
                                currentServerIndex in servers.indices &&
                                httpCause != null &&
                                (httpCause.responseCode == 401 || httpCause.responseCode == 403)
                            ) {
                                val activeServer = servers[currentServerIndex]
                                val resolved = StreamSourceFactory.resolveServer(activeServer, channel)
                                val explicitUa = resolved.headers.entries
                                    .firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }
                                    ?.value
                                    ?.takeIf { it.isNotBlank() }
                                val currentUa = explicitUa ?: StreamSourceFactory.selectDefaultUserAgent(
                                    resolved.url,
                                    resolved.mimeType,
                                    currentSettings.playerUserAgent
                                )
                                triedUasForCurrentServer.add(currentUa)
                                val candidateUas = listOf(
                                    StreamSourceFactory.DEFAULT_USER_AGENT,
                                    StreamSourceFactory.JIO_MOBILE_USER_AGENT,
                                    "okhttp/4.12.0"
                                )
                                val nextUa = candidateUas.firstOrNull { it !in triedUasForCurrentServer }
                                if (nextUa != null) {
                                    triedUasForCurrentServer.add(nextUa)
                                    playStream(activeServer.copy(overrideUserAgent = nextUa), channel)
                                    return
                                }
                            }

                            if (channel != null &&
                                currentServerIndex in servers.indices &&
                                (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED)
                            ) {
                                val activeServer = servers[currentServerIndex]
                                val currentMime = StreamSourceFactory.resolveServer(activeServer, channel).mimeType
                                if (currentMime != null) {
                                    triedMimesForCurrentServer.add(currentMime)
                                }
                                val candidateMimes = listOf(
                                    androidx.media3.common.MimeTypes.APPLICATION_M3U8,
                                    androidx.media3.common.MimeTypes.APPLICATION_MPD
                                )
                                val nextMime = candidateMimes.firstOrNull { it !in triedMimesForCurrentServer }
                                if (nextMime != null) {
                                    triedMimesForCurrentServer.add(nextMime)
                                    playStream(activeServer.copy(mimeType = nextMime), channel)
                                    return
                                }
                            }

                            if (channel != null && currentServerIndex + 1 < servers.size) {
                                val nextServerIndex = currentServerIndex + 1
                                playServerAtIndex(nextServerIndex)
                                return
                            }

                            if (channel != null &&
                                !retriedCurrentChannelOnAuthError &&
                                httpCause != null &&
                                (httpCause.responseCode == 401 || httpCause.responseCode == 403)
                            ) {
                                retriedCurrentChannelOnAuthError = true
                                Toast.makeText(
                                    this@MainActivity,
                                    "Refreshing stream token...",
                                    Toast.LENGTH_SHORT
                                ).show()
                                refreshFeedAndRetryChannel(channel)
                                return
                            }
                        }

                        val codeLabel = httpCause?.let { "HTTP ${it.responseCode} (${error.errorCodeName})" }
                            ?: error.errorCodeName
                        Toast.makeText(
                            this@MainActivity,
                            "Stream error: $codeLabel",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        autoSelectHindiAudioIfAvailable(tracks)
                        updateAudioButtonFromTracks(tracks)
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            btnPlayPause.setImageResource(android.R.drawable.ic_media_pause)
                            autoSelectHindiAudioIfAvailable(exoPlayer.currentTracks)
                            updateAudioButtonFromTracks(exoPlayer.currentTracks)
                        } else if (playbackState == Player.STATE_ENDED && exoPlayer.isCurrentMediaItemLive) {
                            exoPlayer.seekToDefaultPosition()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        }
                    }
                })
            }
    }

    @OptIn(UnstableApi::class)
    private fun playStream(server: StreamServer, channel: Channel? = currentSelectedChannel) {
        isUserPaused = false
        hasAutoAppliedHindiForCurrentStream = false
        player?.let { exo ->
            exo.stop()
            exo.clearMediaItems()
            exo.volume = 1.0f
            val mediaSource = StreamSourceFactory.createMediaSource(
                server = server,
                channel = channel,
                customDefaultUserAgent = currentSettings.playerUserAgent
            )
            exo.setMediaSource(mediaSource)
            exo.prepare()
            exo.playWhenReady = true
        }
    }

    private fun setupPlayerActions() {
        btnAudio.setOnClickListener {
            if (!isScreenLocked) {
                showAudioDialog()
            }
        }

        btnQuality.setOnClickListener {
            if (!isScreenLocked) {
                showQualityDialog()
            }
        }

        btnClosePlayer.setOnClickListener {
            if (isFullscreen) {
                toggleFullscreen(false)
            } else {
                player?.stop()
                player?.clearMediaItems()
                playerContainer.visibility = View.GONE
                swipeRefreshLayout.visibility = View.VISIBLE
                swipeRefreshLayout.isEnabled = true
                rvChannels.visibility = View.VISIBLE
                hideGestureIndicatorImmediately()
                resetPlayerBrightness()
                adapter.setSelected(-1)
                restoreChannelFocus()
            }
        }

        btnPlayPause.setOnClickListener {
            player?.let { exo ->
                if (exo.isPlaying) {
                    isUserPaused = true
                    exo.pause()
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_play)
                } else {
                    isUserPaused = false
                    exo.play()
                    btnPlayPause.setImageResource(android.R.drawable.ic_media_pause)
                }
            }
            restartAutoHideTimer()
        }

        val resizeModes = intArrayOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT,
            AspectRatioFrameLayout.RESIZE_MODE_FILL,
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
        )
        val modeNames = arrayOf(
            "Fit to Screen",
            "Fill / Stretch",
            "Zoom / Crop",
            "Center / Original"
        )

        btnAspectRatio.setOnClickListener {
            if (!isScreenLocked) {
                currentResizeModeIndex = (currentResizeModeIndex + 1) % resizeModes.size
                playerView.resizeMode = resizeModes[currentResizeModeIndex]
                Toast.makeText(this, modeNames[currentResizeModeIndex], Toast.LENGTH_SHORT).show()
                restartAutoHideTimer()
            }
        }

        btnFullscreen.setOnClickListener {
            toggleFullscreen(!isFullscreen)
        }

        setupPlayerSwipeGestures()

        playerView.setOnClickListener {
            if (isScreenLocked) {
                btnLock.animate().cancel()
                btnLock.visibility = View.VISIBLE
                btnLock.alpha = 1f
                btnLock.bringToFront()
                hideHandler.removeCallbacks(hideLockRunnable)
                hideHandler.postDelayed(hideLockRunnable, 3000)
                return@setOnClickListener
            }

            if (areControlsVisible) {
                fadeOutControls()
            } else {
                fadeInControls()
                restartAutoHideTimer()
            }
        }

        btnLock.setOnClickListener {
            isScreenLocked = !isScreenLocked
            if (isScreenLocked) {
                hideHandler.removeCallbacks(hideControlsRunnable)
                fadeOutControls()
                hideGestureIndicatorImmediately()
                btnLock.animate().cancel()
                btnLock.visibility = View.VISIBLE
                btnLock.alpha = 1f
                btnLock.bringToFront()
                btnLock.setImageResource(android.R.drawable.ic_lock_lock)
                btnLock.setColorFilter(Color.RED)
                Toast.makeText(this, "Screen Locked. Tap screen to unlock", Toast.LENGTH_SHORT)
                    .show()
                hideHandler.removeCallbacks(hideLockRunnable)
                hideHandler.postDelayed(hideLockRunnable, 2500)
            } else {
                hideHandler.removeCallbacks(hideLockRunnable)
                btnLock.animate().cancel()
                fadeInControls()
                btnLock.setImageResource(android.R.drawable.ic_lock_idle_lock)
                btnLock.setColorFilter(Color.WHITE)
                Toast.makeText(this, "Screen Unlocked", Toast.LENGTH_SHORT).show()
                restartAutoHideTimer()
            }
        }
    }

    private fun setupPlayerSwipeGestures() {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val minSwipeSlop = maxOf(
            ViewConfiguration.get(this).scaledTouchSlop,
            (14 * resources.displayMetrics.density).toInt()
        )

        var startX = 0f
        var startY = 0f
        var gestureMode = 0 // 0 = none, 1 = volume (left), 2 = brightness (right)
        var initialVolume = 0f
        var initialBrightness = 0.5f

        playerView.setOnTouchListener { view, event ->
            val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (!isLandscape || isScreenLocked || playerContainer.visibility != View.VISIBLE) {
                gestureMode = 0
                return@setOnTouchListener false
            }

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    gestureMode = 0
                    initialVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    initialBrightness = readCurrentBrightness()
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - startX
                    val dy = startY - event.y // Swipe up = positive, down = negative

                    if (gestureMode == 0 && abs(dy) > minSwipeSlop && abs(dy) > abs(dx) * 1.15f) {
                        gestureMode = if (startX < view.width / 2f) 1 else 2
                    }

                    if (gestureMode == 1) {
                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val sensitivityHeight = (view.height * 0.60f).coerceAtLeast(180f)
                        val deltaRatio = dy / sensitivityHeight
                        val targetVolFloat = (initialVolume + deltaRatio * maxVol).coerceIn(0f, maxVol.toFloat())
                        val targetVolInt = targetVolFloat.roundToInt().coerceIn(0, maxVol)
                        if (targetVolInt != audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolInt, 0)
                        }
                        val percent = ((targetVolFloat / maxVol) * 100f).roundToInt().coerceIn(0, 100)
                        showGestureLevel(isVolume = true, percent = percent)
                    } else if (gestureMode == 2) {
                        val sensitivityHeight = (view.height * 0.60f).coerceAtLeast(180f)
                        val deltaBrightness = dy / sensitivityHeight
                        val targetBrightness = (initialBrightness + deltaBrightness).coerceIn(0.01f, 1.0f)
                        val lp = window.attributes
                        lp.screenBrightness = targetBrightness
                        window.attributes = lp
                        val percent = (targetBrightness * 100f).roundToInt().coerceIn(1, 100)
                        showGestureLevel(isVolume = false, percent = percent)
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (gestureMode == 0) {
                        view.performClick()
                    } else {
                        scheduleHideGestureIndicator()
                    }
                    gestureMode = 0
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    if (gestureMode != 0) {
                        scheduleHideGestureIndicator()
                    }
                    gestureMode = 0
                    true
                }

                else -> false
            }
        }
    }

    private fun readCurrentBrightness(): Float {
        val windowBrightness = window.attributes.screenBrightness
        if (windowBrightness in 0.0f..1.0f) {
            return windowBrightness.coerceIn(0.01f, 1.0f)
        }
        return try {
            val sysBrightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
            (sysBrightness / 255f).coerceIn(0.01f, 1.0f)
        } catch (_: Exception) {
            0.5f
        }
    }

    private fun showGestureLevel(isVolume: Boolean, percent: Int) {
        hideHandler.removeCallbacks(hideGestureRunnable)
        gestureIndicator.animate().cancel()
        gestureIndicator.alpha = 1f
        gestureIndicator.visibility = View.VISIBLE

        if (isVolume) {
            ivGestureIcon.setImageResource(
                if (percent <= 0) R.drawable.ic_volume_mute_gesture else R.drawable.ic_volume_gesture
            )
        } else {
            ivGestureIcon.setImageResource(R.drawable.ic_brightness_gesture)
        }
        tvGestureValue.text = "$percent%"
        pbGestureLevel.progress = percent
    }

    private fun scheduleHideGestureIndicator() {
        hideHandler.removeCallbacks(hideGestureRunnable)
        hideHandler.postDelayed(hideGestureRunnable, 700L)
    }

    private fun hideGestureIndicatorImmediately() {
        hideHandler.removeCallbacks(hideGestureRunnable)
        if (::gestureIndicator.isInitialized) {
            gestureIndicator.animate().cancel()
            gestureIndicator.visibility = View.GONE
            gestureIndicator.alpha = 1f
        }
    }

    private fun resetPlayerBrightness() {
        val lp = window.attributes
        if (lp.screenBrightness >= 0f) {
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }

    private fun toggleFullscreen(enable: Boolean) {
        isFullscreen = enable
        val isTv = isRunningOnTV()

        if (enable) {
            if (isDrawerOpen) {
                closeNavigationDrawer()
            }
            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            hideSystemUI(true)
            rootLayout.setPadding(0, 0, 0, 0)
            headerLayout.visibility = View.GONE
            categoryScrollView.visibility = View.GONE
            noticeTickerContainer.visibility = View.GONE
            tvAdminNotice.stopScrolling()
            vNoticeLiveDot.clearAnimation()
            swipeRefreshLayout.isEnabled = false
            swipeRefreshLayout.isRefreshing = false
            swipeRefreshLayout.visibility = View.GONE
            rvChannels.visibility = View.GONE

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
            playerContainer.layoutParams = params
            playerContainer.requestLayout()

            currentResizeModeIndex = 1
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL

        } else {
            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            hideSystemUI(false)
            headerLayout.visibility = View.VISIBLE
            categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
            updateNoticeBannerVisibility()
            swipeRefreshLayout.visibility = View.VISIBLE
            swipeRefreshLayout.isEnabled = true
            rvChannels.visibility = View.VISIBLE

            val density = resources.displayMetrics.density
            val heightInPx = if (isTv) (320 * density).toInt() else (230 * density).toInt()

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightInPx
            )
            playerContainer.layoutParams = params
            playerContainer.requestLayout()

            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT

            setupSystemWindowInsets()
        }

        fadeInControls()
        restartAutoHideTimer()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            playerContainer.visibility == View.VISIBLE
        ) {
            currentResizeModeIndex = 1
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
        } else if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT && !isFullscreen) {
            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            hideGestureIndicatorImmediately()
        }
    }

    private fun restartAutoHideTimer() {
        hideHandler.removeCallbacks(hideControlsRunnable)
        if (!isScreenLocked) {
            hideHandler.postDelayed(hideControlsRunnable, 2000)
        }
    }

    private fun fadeOutControls() {
        areControlsVisible = false
        val duration = 300L

        playerTopOverlay.animate().cancel()
        playerTopOverlay.animate().alpha(0f).setDuration(duration).withEndAction {
            if (!areControlsVisible) {
                playerTopOverlay.visibility = View.GONE
            }
        }.start()

        playerBottomOverlay.animate().cancel()
        playerBottomOverlay.animate().alpha(0f).setDuration(duration).withEndAction {
            if (!areControlsVisible) {
                playerBottomOverlay.visibility = View.GONE
            }
        }.start()

        if (!isScreenLocked) {
            btnLock.animate().cancel()
            btnLock.animate().alpha(0f).setDuration(duration).withEndAction {
                if (!areControlsVisible && !isScreenLocked) {
                    btnLock.visibility = View.GONE
                }
            }.start()
        }
    }

    private fun fadeInControls() {
        areControlsVisible = true
        val duration = 250L

        if (!isScreenLocked) {
            playerTopOverlay.animate().cancel()
            playerTopOverlay.visibility = View.VISIBLE
            playerTopOverlay.animate().alpha(1f).setDuration(duration).start()

            playerBottomOverlay.animate().cancel()
            playerBottomOverlay.visibility = View.VISIBLE
            playerBottomOverlay.animate().alpha(1f).setDuration(duration).start()

            btnLock.animate().cancel()
            btnLock.visibility = View.VISIBLE
            btnLock.animate().alpha(1f).setDuration(duration).start()

            btnPlayPause.post {
                btnPlayPause.requestFocus()
            }
        }
    }

    private fun hideSystemUI(hide: Boolean) {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        if (hide) {
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun setupBackPressHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (handleCustomBackPress()) return
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        })
    }

    private fun handleCustomBackPress(): Boolean {
        val isTv = isRunningOnTV()

        if (isDrawerOpen) {
            closeNavigationDrawer()
            return true
        }

        if (isSearchOpen) {
            setSearchOpen(false)
            return true
        }

        if (isFullscreen && !isTv) {
            toggleFullscreen(false)
            return true
        }

        if (playerContainer.visibility == View.VISIBLE) {
            player?.stop()
            player?.clearMediaItems()
            playerContainer.visibility = View.GONE
            isFullscreen = false

            headerLayout.visibility = View.VISIBLE
            categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
            swipeRefreshLayout.visibility = View.VISIBLE
            swipeRefreshLayout.isEnabled = true
            rvChannels.visibility = View.VISIBLE

            if (isTv) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }

            adapter.setSelected(-1)
            currentResizeModeIndex = 0
            playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            hideGestureIndicatorImmediately()
            resetPlayerBrightness()
            hideSystemUI(false)
            restoreChannelFocus()
            return true
        }

        return false
    }

    override fun onResume() {
        super.onResume()
        if (playerContainer.visibility == View.VISIBLE && !isUserPaused && updateDialog?.isShowing != true) {
            player?.play()
        }
        updateSubscriptionUiState()
    }

    override fun onPause() {
        super.onPause()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        authStateListener?.let { firebaseAuth.removeAuthStateListener(it) }
        authStateListener = null
        stopFirestoreListeners()
        requestQueue?.cancelAll(TAG_CHANNEL_FETCH)
        requestQueue?.cancelAll(TAG_APP_UPDATE)
        expiryRunnable?.let { expiryHandler.removeCallbacks(it) }
        expiryRunnable = null
        splashRunnable?.let { hideHandler.removeCallbacks(it) }
        splashRunnable = null
        pendingShowUpdateAfterSplash = null
        pendingExpiredShowAction = null
        updateDialog?.dismiss()
        updateDialog = null
        isShowingAdminPushUpdateDialog = false
        activeAdminUpdateSignature = ""
        parseExecutor.shutdownNow()
        hideHandler.removeCallbacks(hideControlsRunnable)
        hideHandler.removeCallbacks(hideLockRunnable)
        hideHandler.removeCallbacks(hideGestureRunnable)
        player?.release()
        player = null
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isDrawerOpen) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    closeNavigationDrawer()
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER -> {
                    currentFocus?.performClick()
                    return true
                }
                else -> return super.onKeyDown(keyCode, event)
            }
        }
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER -> {
                if (playerContainer.visibility == View.VISIBLE) {
                    if (isScreenLocked) {
                        btnLock.visibility = View.VISIBLE
                        btnLock.alpha = 1f
                        btnLock.requestFocus()
                        hideHandler.removeCallbacks(hideLockRunnable)
                        hideHandler.postDelayed(hideLockRunnable, 3000)
                        return true
                    }

                    if (!areControlsVisible) {
                        fadeInControls()
                        btnPlayPause.requestFocus()
                        restartAutoHideTimer()
                        return true
                    }
                    currentFocus?.performClick()
                    return true
                }

                if (currentFocus is EditText) {
                    return super.onKeyDown(keyCode, event)
                }

                if (event?.repeatCount == 0) {
                    handledDpadLongPress = false
                    event.startTracking()
                }
                return true
            }

            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (playerContainer.visibility == View.VISIBLE && !areControlsVisible && !isScreenLocked) {
                    fadeInControls()
                    btnPlayPause.requestFocus()
                    restartAutoHideTimer()
                    return true
                }
            }

            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                btnPlayPause.performClick()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent?): Boolean {
        if (!isDrawerOpen &&
            playerContainer.visibility != View.VISIBLE &&
            (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
        ) {
            handledDpadLongPress = true
            val focused = currentFocus
            if (focused != null && focused.isLongClickable) {
                focused.performLongClick()
            }
            return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (!isDrawerOpen &&
            playerContainer.visibility != View.VISIBLE &&
            currentFocus !is EditText &&
            (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
        ) {
            if (!handledDpadLongPress) {
                currentFocus?.performClick()
            }
            handledDpadLongPress = false
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    @OptIn(UnstableApi::class)
    private fun findHttpErrorCause(error: Throwable?): HttpDataSource.InvalidResponseCodeException? {
        var current = error
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current
            }
            current = current.cause
        }
        return null
    }

    companion object {
        private const val TAG_CHANNEL_FETCH = "channel_fetch"
        private const val TAG_APP_UPDATE = "app_update"
        private const val PREFS_FAVORITES = "MiniTvFavorites"
        private const val KEY_FAVORITE_CHANNELS_V2 = "favorite_channel_names_v2"
        private const val CATEGORY_ALL = "All"
        private const val CATEGORY_FAVORITE = "Favorite"
    }

    private fun resolveChannelFeedUrl(): String {
        return currentSettings.channelFeedUrl.trim()
    }

    private fun resolveActiveFeedUrls(): List<String> {
        val urls = LinkedHashSet<String>()
        val primaryUrl = resolveChannelFeedUrl()
        if (currentSettings.includeDefaultFeed && primaryUrl.startsWith("http", ignoreCase = true)) {
            urls.add(primaryUrl)
        }
        currentPlaylists
            .filter { it.enabled && it.url.trim().startsWith("http", ignoreCase = true) }
            .forEach { urls.add(it.url.trim()) }
        return urls.toList()
    }

    private fun buildFeedSourceSignature(): String {
        return resolveActiveFeedUrls().joinToString("|")
    }

    private fun evaluateAdminPushUpdate(): Boolean {
        if (isFinishing || isDestroyed) return false
        val settings = currentSettings
        if (!settings.updateEnabled) {
            if (isShowingAdminPushUpdateDialog) {
                updateDialog?.dismiss()
                updateDialog = null
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
            }
            return false
        }

        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val currentVersionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
        val currentVersionName = packageInfo.versionName ?: "1.0"
        val targetVersionCode = settings.updateVersionCode

        if (targetVersionCode <= 0L || currentVersionCode >= targetVersionCode) {
            if (isShowingAdminPushUpdateDialog) {
                updateDialog?.dismiss()
                updateDialog = null
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
            }
            return true
        }

        if (!settings.updateForce && dismissedAdminUpdateVersionCode == targetVersionCode) {
            return true
        }

        val signature = listOf(
            settings.updateVersionCode,
            settings.updateVersionName,
            settings.updateForce,
            settings.updateTitle,
            settings.updateWhatsNew,
            settings.updateMessage,
            settings.updateUrl,
            settings.updateButtonText
        ).joinToString("|")

        if (isShowingAdminPushUpdateDialog && activeAdminUpdateSignature == signature && updateDialog?.isShowing == true) {
            return true
        }

        val title = settings.updateTitle.trim().ifBlank {
            if (settings.updateForce) "Update Required" else "Update Available"
        }
        val newVersion = settings.updateVersionName.trim().ifBlank { "v$targetVersionCode" }
        val whatsNew = settings.updateWhatsNew.trim().replace("\\n", "\n")
            .ifBlank { "Bug Fixes & Better Stability" }
        val message = settings.updateMessage.trim().replace("\\n", "\n")
            .ifBlank { "A new version of MiniTV is ready. Please update to continue." }
        val updateUrl = settings.updateUrl.trim()
        val buttonText = settings.updateButtonText.trim().ifBlank { "UPDATE NOW" }

        val showAction: () -> Unit = {
            if (!isFinishing && !isDestroyed) {
                if (updateDialog?.isShowing == true) {
                    updateDialog?.dismiss()
                    updateDialog = null
                }
                isShowingAdminPushUpdateDialog = true
                activeAdminUpdateSignature = signature
                showUpdateDialog(
                    title = title,
                    currentVersion = currentVersionName,
                    newVersion = newVersion,
                    whatsNew = whatsNew,
                    message = message,
                    updateUrl = updateUrl,
                    buttonText = buttonText,
                    forceUpdate = settings.updateForce,
                    isAdminPush = true,
                    versionCodeForDismiss = targetVersionCode
                )
            }
        }

        if (!isSplashFinished) {
            pendingShowUpdateAfterSplash = { window.decorView.post(showAction) }
        } else {
            window.decorView.post(showAction)
        }
        return true
    }

    private fun checkAppUpdate() {
        evaluateAdminPushUpdate()
    }

    private fun showUpdateDialog(
        title: String,
        currentVersion: String,
        newVersion: String,
        whatsNew: String,
        message: String,
        updateUrl: String,
        buttonText: String,
        forceUpdate: Boolean,
        isAdminPush: Boolean = false,
        versionCodeForDismiss: Long = -1L
    ) {
        if (isFinishing || isDestroyed) return
        if (updateDialog?.isShowing == true) return

        player?.pause()

        val dialogView = layoutInflater.inflate(R.layout.dialog_app_update, null)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tvUpdateTitle)
        val tvAppName = dialogView.findViewById<TextView>(R.id.tvUpdateAppName)
        val tvCurrent = dialogView.findViewById<TextView>(R.id.tvCurrentVersion)
        val tvNew = dialogView.findViewById<TextView>(R.id.tvNewVersion)
        val tvWhatsNew = dialogView.findViewById<TextView>(R.id.tvWhatsNew)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tvUpdateMessage)
        val btnUpdateNow = dialogView.findViewById<TextView>(R.id.btnUpdateNow)
        val btnUpdateLater = dialogView.findViewById<TextView>(R.id.btnUpdateLater)

        tvTitle.text = title
        tvAppName.text = "MiniTV"
        tvCurrent.text = "Current $currentVersion"
        tvNew.text = "New Version $newVersion"
        tvWhatsNew.text = whatsNew
        tvMessage.text = message
        btnUpdateNow.text = buttonText

        btnUpdateNow.applyTvFocusEffect(1.04f)
        btnUpdateLater.visibility = if (forceUpdate) View.GONE else View.VISIBLE
        btnUpdateLater.applyTvFocusEffect(1.04f)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(!forceUpdate)
            .create()

        dialog.setCancelable(!forceUpdate)
        dialog.setCanceledOnTouchOutside(!forceUpdate)
        dialog.setOnDismissListener {
            if (updateDialog === dialog) {
                updateDialog = null
            }
            if (isAdminPush) {
                isShowingAdminPushUpdateDialog = false
                activeAdminUpdateSignature = ""
                if (!forceUpdate && versionCodeForDismiss > 0L) {
                    dismissedAdminUpdateVersionCode = versionCodeForDismiss
                }
            }
        }

        btnUpdateNow.setOnClickListener {
            if (updateUrl.isBlank()) {
                Toast.makeText(this, "Update link unavailable", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl))
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(this, "Unable to open update link", Toast.LENGTH_SHORT).show()
            }
        }

        btnUpdateLater.setOnClickListener {
            if (!forceUpdate) {
                if (isAdminPush && versionCodeForDismiss > 0L) {
                    dismissedAdminUpdateVersionCode = versionCodeForDismiss
                }
                dialog.dismiss()
            }
        }

        updateDialog = dialog
        dialog.show()

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val maxDialogWidth = (360 * resources.displayMetrics.density).toInt()
            val screenMarginWidth = (resources.displayMetrics.widthPixels * 0.90f).toInt()
            setLayout(minOf(maxDialogWidth, screenMarginWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.75f)
        }

        btnUpdateNow.post {
            btnUpdateNow.requestFocus()
        }
    }

    private fun refreshFeedAndRetryChannel(targetChannel: Channel) {
        val urls = resolveActiveFeedUrls()
        if (urls.isEmpty()) return
        val onRefreshed: () -> Unit = {
            val refreshed = allChannels.firstOrNull {
                (targetChannel.id.isNotEmpty() && it.id == targetChannel.id) ||
                    it.name.equals(targetChannel.name, ignoreCase = true)
            }
            if (refreshed != null) {
                currentSelectedChannel = refreshed
                currentServerIndex = 0
                val servers = getChannelServers(refreshed)
                if (servers.isNotEmpty()) {
                    playServerAtIndex(0)
                }
            }
        }
        if (urls.size == 1) {
            fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = false, onSuccess = onRefreshed)
        } else {
            fetchMultipleChannelFeeds(urls, showLoadedToast = false, onSuccess = onRefreshed)
        }
    }

    private fun fetchChannelsGist() {
        if (currentFirebaseUser == null) return
        val urls = resolveActiveFeedUrls()
        val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)

        // 1. Instant cache-first load (<10ms) off the main thread so channels appear immediately
        parseExecutor.execute {
            val cachedRaw = prefs.getString("cached_raw_feed", null)
            var loadedFromCache = false
            if (!cachedRaw.isNullOrBlank()) {
                try {
                    val cachedResult = parseFeedPayload(cachedRaw)
                    if (cachedResult.channels.isNotEmpty()) {
                        val sig = "${cachedRaw.length}:${cachedRaw.hashCode()}"
                        lastAppliedFeedSignature = sig
                        loadedFromCache = true
                        hasCachedChannelsOnLaunch = true
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                applyFetchedChannels(cachedResult.channels, showToast = false)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
            if (!loadedFromCache) {
                // No cache yet: fetch immediately from network
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        if (urls.isEmpty()) {
                            isInitialFeedFetchRunning = false
                            swipeRefreshLayout.isRefreshing = false
                            applyFetchedChannels(emptyList(), showToast = false)
                        } else {
                            isInitialFeedFetchRunning = true
                            if (urls.size == 1) {
                                fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = true)
                            } else {
                                fetchMultipleChannelFeeds(urls, showLoadedToast = true)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun triggerHomeAutoRefreshAfterSplash() {
        if (playerContainer.visibility == View.VISIBLE) return
        if (hasCachedChannelsOnLaunch) {
            swipeRefreshLayout.post {
                if (!isFinishing && !isDestroyed && playerContainer.visibility != View.VISIBLE) {
                    swipeRefreshLayout.isRefreshing = true
                    refreshHomeFeed(isManual = false)
                }
            }
        } else if (isInitialFeedFetchRunning) {
            swipeRefreshLayout.post {
                if (!isFinishing && !isDestroyed && isInitialFeedFetchRunning && playerContainer.visibility != View.VISIBLE) {
                    swipeRefreshLayout.isRefreshing = true
                }
            }
        }
    }

    private fun refreshHomeFeed(isManual: Boolean) {
        if (currentFirebaseUser == null) {
            swipeRefreshLayout.isRefreshing = false
            isInitialFeedFetchRunning = false
            if (isManual) {
                Toast.makeText(
                    this,
                    "Please sign in with Google first.",
                    Toast.LENGTH_SHORT
                ).show()
                showCustomSignInOverlay()
            }
            return
        }
        val urls = resolveActiveFeedUrls()
        requestQueue?.cancelAll(TAG_CHANNEL_FETCH)
        if (urls.isEmpty()) {
            val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
            prefs.edit().remove("cached_raw_feed").apply()
            lastAppliedFeedSignature = ""
            isInitialFeedFetchRunning = false
            swipeRefreshLayout.isRefreshing = false
            applyFetchedChannels(emptyList(), showToast = false)
            if (isManual) {
                Toast.makeText(
                    this,
                    "No active playlists enabled in Web Admin Panel.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        isInitialFeedFetchRunning = true
        if (urls.size == 1) {
            fetchChannelsFromUrl(urls.first(), depth = 0, showLoadedToast = isManual)
        } else {
            fetchMultipleChannelFeeds(urls, showLoadedToast = isManual)
        }
        if (isManual) {
            checkAppUpdate()
        }
    }

    private fun resolveLastChannelIndex(): Int {
        if (displayedList.isEmpty()) return RecyclerView.NO_POSITION
        if (lastFocusedChannelPosition in displayedList.indices) {
            val itemAtPos = displayedList[lastFocusedChannelPosition]
            if ((lastFocusedChannelId.isNotEmpty() && itemAtPos.id == lastFocusedChannelId) ||
                (lastFocusedChannelName.isNotEmpty() && itemAtPos.name == lastFocusedChannelName)
            ) {
                return lastFocusedChannelPosition
            }
        }
        if (lastFocusedChannelId.isNotEmpty()) {
            val byId = displayedList.indexOfFirst { it.id == lastFocusedChannelId }
            if (byId != -1) return byId
        }
        if (lastFocusedChannelName.isNotEmpty()) {
            val byName = displayedList.indexOfFirst { it.name == lastFocusedChannelName }
            if (byName != -1) return byName
        }
        return if (lastFocusedChannelPosition in displayedList.indices) {
            lastFocusedChannelPosition
        } else {
            RecyclerView.NO_POSITION
        }
    }

    private fun restoreChannelFocus() {
        if (displayedList.isEmpty()) return
        val targetIndex = resolveLastChannelIndex()
        if (targetIndex !in displayedList.indices) {
            if (isRunningOnTV()) restoreChannelFocusOrFirst()
            return
        }
        focusChannelAtIndex(targetIndex)
    }

    private fun restoreChannelFocusOrFirst() {
        if (displayedList.isEmpty()) return
        val targetIndex = resolveLastChannelIndex().let {
            if (it in displayedList.indices) it else 0
        }
        focusChannelAtIndex(targetIndex)
    }

    private fun focusChannelAtIndex(targetIndex: Int) {
        if (targetIndex !in displayedList.indices) return
        rvChannels.post {
            if (isFinishing || isDestroyed || rvChannels.visibility != View.VISIBLE) return@post
            val existingHolder = rvChannels.findViewHolderForAdapterPosition(targetIndex)
            if (existingHolder != null) {
                existingHolder.itemView.requestFocus()
            } else {
                (rvChannels.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(targetIndex, 0)
                rvChannels.post {
                    if (isFinishing || isDestroyed || rvChannels.visibility != View.VISIBLE) return@post
                    rvChannels.findViewHolderForAdapterPosition(targetIndex)?.itemView?.requestFocus()
                }
            }
        }
    }

    private data class ParsedFeedResult(
        val channels: List<Channel>,
        val fallbackUrl: String?
    )

    private fun fetchChannelsFromUrl(
        url: String,
        depth: Int,
        showLoadedToast: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        val prefs = getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
        val queue = requestQueue ?: Volley.newRequestQueue(applicationContext).also { requestQueue = it }
        val request = object : StringRequest(
            Request.Method.GET,
            url,
            Response.Listener { response ->
                if (!isFinishing && !isDestroyed) {
                    parseExecutor.execute {
                        try {
                            val trimmed = response.trim()
                            val parsed = parseFeedPayload(trimmed)

                            if (parsed.channels.isEmpty() && parsed.fallbackUrl != null && depth < 2) {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        fetchChannelsFromUrl(parsed.fallbackUrl, depth + 1, showLoadedToast, onSuccess)
                                    }
                                }
                            } else if (parsed.channels.isNotEmpty()) {
                                val newSig = "${trimmed.length}:${trimmed.hashCode()}"
                                val hadChannelsBefore = lastAppliedFeedSignature.isNotEmpty()
                                val changed = newSig != lastAppliedFeedSignature
                                if (changed) {
                                    prefs.edit().putString("cached_raw_feed", trimmed).apply()
                                    lastAppliedFeedSignature = newSig
                                }
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                        if (changed) {
                                            applyFetchedChannels(
                                                parsed.channels,
                                                showToast = showLoadedToast && !hadChannelsBefore
                                            )
                                        } else if (showLoadedToast && hadChannelsBefore) {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Refreshed ${allChannels.size} channels",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                        onSuccess?.invoke()
                                    }
                                }
                            } else if (depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                        Toast.makeText(
                                            this@MainActivity,
                                            "No channels found in feed",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            } else {
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        isInitialFeedFetchRunning = false
                                        swipeRefreshLayout.isRefreshing = false
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    isInitialFeedFetchRunning = false
                                    swipeRefreshLayout.isRefreshing = false
                                    if (depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Failed to load channels: ${e.message}",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                    }
                }
            },
            Response.ErrorListener { error ->
                error.printStackTrace()
                if (!isFinishing && !isDestroyed) {
                    isInitialFeedFetchRunning = false
                    swipeRefreshLayout.isRefreshing = false
                }
                if (!isFinishing && !isDestroyed && depth == 0 && lastAppliedFeedSignature.isEmpty()) {
                    val statusCode = error.networkResponse?.statusCode
                    val msg = if (statusCode != null) {
                        "Failed to load channels (Code: $statusCode)"
                    } else {
                        "Failed to load channels: ${error.message ?: "Network error"}"
                    }
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            override fun parseNetworkResponse(response: NetworkResponse?): Response<String> {
                val parsed = response?.data?.let { String(it, Charsets.UTF_8) } ?: ""
                return Response.success(parsed, HttpHeaderParser.parseCacheHeaders(response))
            }

            override fun getHeaders(): MutableMap<String, String> {
                return hashMapOf(
                    "User-Agent" to "Mozilla/5.0 (Android; Mobile)",
                    "Accept" to "application/json, text/plain, */*"
                )
            }
        }.apply {
            setShouldCache(false)
            retryPolicy = DefaultRetryPolicy(10_000, 1, 1.0f)
            tag = TAG_CHANNEL_FETCH
        }
        queue.add(request)
    }

    private fun fetchMultipleChannelFeeds(
        urls: List<String>,
        showLoadedToast: Boolean,
        onSuccess: (() -> Unit)? = null
    ) {
        val queue = requestQueue ?: Volley.newRequestQueue(applicationContext).also { requestQueue = it }
        val resultsLock = Any()
        val orderedResults = arrayOfNulls<List<Channel>>(urls.size)
        var completedCount = 0

        fun onSingleFeedSettled() {
            val allLists: List<List<Channel>>? = synchronized(resultsLock) {
                completedCount++
                if (completedCount < urls.size) null
                else orderedResults.map { it ?: emptyList() }
            }
            if (allLists == null) return

            parseExecutor.execute {
                val merged = ArrayList<Channel>()
                val seen = HashSet<String>()
                for (list in allLists) {
                    for (ch in list) {
                        val key = "${ch.name.trim().lowercase()}|${ch.servers.firstOrNull()?.url.orEmpty().trim()}"
                        if (seen.add(key)) {
                            merged.add(ch)
                        }
                    }
                }
                val sig = "multi:${urls.joinToString(",")}:${merged.size}:${merged.hashCode()}"
                val changed = sig != lastAppliedFeedSignature
                lastAppliedFeedSignature = sig

                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        isInitialFeedFetchRunning = false
                        swipeRefreshLayout.isRefreshing = false
                        if (changed || allChannels.isEmpty()) {
                            applyFetchedChannels(merged, showToast = showLoadedToast)
                        } else if (showLoadedToast) {
                            Toast.makeText(
                                this@MainActivity,
                                "Refreshed ${allChannels.size} channels",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        onSuccess?.invoke()
                    }
                }
            }
        }

        urls.forEachIndexed { index, feedUrl ->
            fun fetchOne(targetUrl: String, depth: Int) {
                val req = object : StringRequest(
                    Request.Method.GET,
                    targetUrl,
                    Response.Listener { response ->
                        if (isFinishing || isDestroyed) return@Listener
                        parseExecutor.execute {
                            try {
                                val parsed = parseFeedPayload(response.trim())
                                if (parsed.channels.isEmpty() && parsed.fallbackUrl != null && depth < 1) {
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) {
                                            fetchOne(parsed.fallbackUrl, depth + 1)
                                        }
                                    }
                                    return@execute
                                }
                                synchronized(resultsLock) {
                                    orderedResults[index] = parsed.channels
                                }
                            } catch (_: Exception) {
                                synchronized(resultsLock) {
                                    orderedResults[index] = emptyList()
                                }
                            }
                            onSingleFeedSettled()
                        }
                    },
                    Response.ErrorListener {
                        synchronized(resultsLock) {
                            orderedResults[index] = emptyList()
                        }
                        onSingleFeedSettled()
                    }
                ) {
                    override fun parseNetworkResponse(response: NetworkResponse?): Response<String> {
                        val parsed = response?.data?.let { String(it, Charsets.UTF_8) } ?: ""
                        return Response.success(parsed, HttpHeaderParser.parseCacheHeaders(response))
                    }

                    override fun getHeaders(): MutableMap<String, String> {
                        return hashMapOf(
                            "User-Agent" to "Mozilla/5.0 (Android; Mobile)",
                            "Accept" to "application/json, text/plain, */*"
                        )
                    }
                }.apply {
                    setShouldCache(false)
                    retryPolicy = DefaultRetryPolicy(10_000, 1, 1.0f)
                    tag = TAG_CHANNEL_FETCH
                }
                queue.add(req)
            }
            fetchOne(feedUrl, 0)
        }
    }

    private fun parseCustomHeadersRaw(raw: String): Map<String, String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyMap()
        if (trimmed.startsWith("{")) {
            try {
                val obj = JSONObject(trimmed)
                val map = LinkedHashMap<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next().trim()
                    val value = obj.optString(key, "").trim()
                    if (key.isNotEmpty() && value.isNotEmpty()) {
                        map[key] = value
                    }
                }
                if (map.isNotEmpty()) return map
            } catch (_: Exception) {
                // Fall back to key=value / Cookie=... parser below
            }
        }
        return parseHeaderString(trimmed)
    }

    private fun toPinnedChannel(custom: CustomPinnedChannel): Channel? {
        val streamUrl = custom.streamUrl.trim()
        val name = custom.name.trim()
        if (name.isEmpty() || streamUrl.isEmpty()) return null
        val category = custom.category.trim().ifBlank { "Live" }
        val logoUrl = custom.logoUrl.trim()
        val drmScheme = custom.drmScheme.trim().lowercase(Locale.US)
        val drmLicense = custom.drmLicense.trim()
        val headers = parseCustomHeadersRaw(custom.headersRaw)
        val server = StreamServer(
            url = streamUrl,
            label = "Server 1",
            drmScheme = drmScheme,
            drmLicense = drmLicense,
            headers = headers
        )
        return Channel(
            id = "pinned_${custom.id}",
            name = name,
            logo = logoUrl,
            logoUrl = logoUrl,
            category = category,
            serverList = listOf(streamUrl),
            servers = listOf(server),
            drmScheme = drmScheme,
            drmLicense = drmLicense,
            headers = headers
        )
    }

    private fun applyFetchedChannels(channels: List<Channel>, showToast: Boolean) {
        fetchedFeedChannels = channels
        rebuildCombinedChannelList(showToast = showToast)
    }

    private fun rebuildCombinedChannelList(showToast: Boolean) {
        val pinnedList = currentCustomPinnedChannels
            .filter { it.enabled && it.name.isNotBlank() && it.streamUrl.isNotBlank() }
            .sortedWith(
                compareBy<CustomPinnedChannel> { it.sortOrder }
                    .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
            )
            .mapNotNull { toPinnedChannel(it) }

        val combined = ArrayList<Channel>(pinnedList.size + fetchedFeedChannels.size)
        val seenIds = HashSet<String>(pinnedList.size + fetchedFeedChannels.size)
        for (ch in pinnedList) {
            if (seenIds.add(ch.id)) {
                combined.add(ch)
            }
        }
        for (ch in fetchedFeedChannels) {
            if (ch.id.isBlank() || seenIds.add(ch.id)) {
                combined.add(ch)
            }
        }

        allChannels.clear()
        allChannels.addAll(combined)
        setupCategories()
        filterChannels(etSearch.text.toString())

        if (isRunningOnTV() && displayedList.isNotEmpty() && playerContainer.visibility != View.VISIBLE && overlayCustomSignIn.visibility != View.VISIBLE) {
            if (lastFocusedChannelPosition != RecyclerView.NO_POSITION) {
                restoreChannelFocus()
            } else if (currentFocus == null || currentFocus === rvChannels) {
                restoreChannelFocusOrFirst()
            }
        }

        if (showToast) {
            Toast.makeText(
                this@MainActivity,
                "Loaded ${allChannels.size} channels",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun parseFeedPayload(trimmed: String): ParsedFeedResult {
        val fetchedList = ArrayList<Channel>()
        var firstFallbackUrl: String? = null
        var baseStreamUrl = ""

        when {
            trimmed.startsWith("[") -> {
                val jsonArray = JSONArray(trimmed)
                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.opt(i)
                    when (item) {
                        is JSONObject -> {
                            parseChannelObject(item, baseStreamUrl)?.let { fetchedList.add(it) }
                        }
                        is String -> {
                            val str = item.trim()
                            if (str.startsWith("http", ignoreCase = true)) {
                                if (firstFallbackUrl == null) firstFallbackUrl = str
                                if (baseStreamUrl.isEmpty()) baseStreamUrl = str
                            }
                        }
                    }
                }
            }

            trimmed.startsWith("{") -> {
                val rootObj = JSONObject(trimmed)
                val nestedArray = rootObj.optJSONArray("channels")
                    ?: rootObj.optJSONArray("Channel")
                    ?: rootObj.optJSONArray("data")
                val nestedObj = if (nestedArray == null) {
                    rootObj.optJSONObject("channels")
                        ?: rootObj.optJSONObject("Channel")
                        ?: rootObj.optJSONObject("data")
                } else {
                    null
                }

                if (nestedArray != null) {
                    for (i in 0 until nestedArray.length()) {
                        val item = nestedArray.opt(i)
                        if (item is JSONObject) {
                            parseChannelObject(item, baseStreamUrl)?.let { fetchedList.add(it) }
                        } else if (item is String && item.startsWith("http", ignoreCase = true)) {
                            if (firstFallbackUrl == null) firstFallbackUrl = item.trim()
                            if (baseStreamUrl.isEmpty()) baseStreamUrl = item.trim()
                        }
                    }
                } else if (nestedObj != null) {
                    val keys = nestedObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = nestedObj.opt(key)
                        if (value is JSONObject) {
                            parseChannelObject(value, baseStreamUrl)?.let { fetchedList.add(it) }
                        } else if (value is String && value.startsWith("http", ignoreCase = true)) {
                            if (firstFallbackUrl == null) firstFallbackUrl = value.trim()
                            if (baseStreamUrl.isEmpty()) baseStreamUrl = value.trim()
                        }
                    }
                } else if (rootObj.has("name") && (rootObj.has("serverList") || rootObj.has("servers") || rootObj.has("url"))) {
                    parseChannelObject(rootObj, baseStreamUrl)?.let { fetchedList.add(it) }
                } else {
                    val keys = rootObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = rootObj.opt(key)
                        when (value) {
                            is JSONObject -> {
                                parseChannelObject(value, baseStreamUrl)?.let { fetchedList.add(it) }
                            }
                            is String -> {
                                val str = value.trim()
                                if (str.startsWith("http", ignoreCase = true)) {
                                    if (firstFallbackUrl == null) firstFallbackUrl = str
                                    if (baseStreamUrl.isEmpty()) baseStreamUrl = str
                                }
                            }
                        }
                    }
                }
            }

            trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.contains("#EXTINF", ignoreCase = true) -> {
                fetchedList.addAll(parseM3uChannels(trimmed))
            }

            trimmed.startsWith("http", ignoreCase = true) -> {
                firstFallbackUrl = trimmed.lines().first().trim()
            }
        }

        return ParsedFeedResult(fetchedList, firstFallbackUrl)
    }

    private fun resolveChannelUrl(rawUrl: String, baseStreamUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        if (baseStreamUrl.isEmpty()) return trimmed
        val cleanBase = baseStreamUrl.trimEnd('/')
        val cleanPath = trimmed.trimStart('/')
        return "$cleanBase/$cleanPath"
    }

    private fun parseChannelObject(obj: JSONObject, baseStreamUrl: String): Channel? {
        val id = obj.optString("id", "")
        val name = obj.optString("name", obj.optString("title", "")).trim()
        val logo = obj.optString("logo", obj.optString("tvgLogo", ""))
        val logoUrl = obj.optString("logoUrl", logo)
        val category = obj.optString("category", obj.optString("group", "All")).ifBlank { "All" }

        val channelHeaders = extractHeaders(obj)
        val channelDrmScheme = extractDrmScheme(obj)
        val channelDrmLicense = extractDrmLicense(obj)
        val channelKeyId = obj.optString("keyId", obj.optString("kid", ""))
        val channelKey = obj.optString("key", "")
        val channelMime = StreamSourceFactory.normalizeMimeType(
            obj.optString("mimeType", obj.optString("type", ""))
        )

        val serversUrlList = ArrayList<String>()
        val parsedServers = ArrayList<StreamServer>()
        val serverItems = ArrayList<Any>()
        val serverArray = obj.optJSONArray("serverList") ?: obj.optJSONArray("servers")
        if (serverArray != null) {
            for (j in 0 until serverArray.length()) {
                serverArray.opt(j)?.let { serverItems.add(it) }
            }
        } else {
            val serverObj = obj.optJSONObject("serverList") ?: obj.optJSONObject("servers")
            if (serverObj != null) {
                val keys = serverObj.keys()
                while (keys.hasNext()) {
                    serverObj.opt(keys.next())?.let { serverItems.add(it) }
                }
            }
        }

        for (rawItem in serverItems) {
            if (rawItem is JSONObject) {
                val rawUrl = extractFirstNonBlank(
                    rawItem,
                    "url", "streamUrl", "mpd", "link", "stream", "src", "hls", "m3u8", "dash"
                )
                val sUrl = resolveChannelUrl(rawUrl, baseStreamUrl)
                if (sUrl.isNotEmpty()) {
                    val sHeaders = LinkedHashMap(channelHeaders).apply {
                        putAll(extractHeaders(rawItem))
                    }
                    val sScheme = extractDrmScheme(rawItem).ifBlank { channelDrmScheme }
                    val sLicense = extractDrmLicense(rawItem).ifBlank { channelDrmLicense }
                    val sKeyId = rawItem.optString("keyId", rawItem.optString("kid", channelKeyId))
                    val sKey = rawItem.optString("key", channelKey)
                    val sMime = StreamSourceFactory.normalizeMimeType(
                        rawItem.optString("mimeType", rawItem.optString("type", ""))
                    ) ?: channelMime
                    val sLabel = rawItem.optString("label", rawItem.optString("name", ""))

                    serversUrlList.add(sUrl)
                    parsedServers.add(
                        StreamServer(
                            url = sUrl,
                            label = sLabel,
                            mimeType = sMime,
                            drmScheme = sScheme,
                            drmLicense = sLicense,
                            keyId = sKeyId,
                            key = sKey,
                            headers = sHeaders
                        )
                    )
                }
            } else if (rawItem is String) {
                val sUrl = resolveChannelUrl(rawItem, baseStreamUrl)
                if (sUrl.isNotEmpty() && sUrl != "null") {
                    serversUrlList.add(sUrl)
                    parsedServers.add(
                        StreamServer(
                            url = sUrl,
                            mimeType = channelMime,
                            drmScheme = channelDrmScheme,
                            drmLicense = channelDrmLicense,
                            keyId = channelKeyId,
                            key = channelKey,
                            headers = channelHeaders
                        )
                    )
                }
            }
        }

        // Also support single-URL channel object ("url" / "streamUrl" / "mpd" / "server" / ...)
        if (parsedServers.isEmpty()) {
            val singleRaw = extractFirstNonBlank(
                obj,
                "url", "streamUrl", "mpd", "server", "link", "stream", "src", "hls", "m3u8", "dash"
            )
            val singleUrl = resolveChannelUrl(singleRaw, baseStreamUrl)
            if (singleUrl.isNotEmpty()) {
                serversUrlList.add(singleUrl)
                parsedServers.add(
                    StreamServer(
                        url = singleUrl,
                        mimeType = channelMime,
                        drmScheme = channelDrmScheme,
                        drmLicense = channelDrmLicense,
                        keyId = channelKeyId,
                        key = channelKey,
                        headers = channelHeaders
                    )
                )
            }
        }

        if (name.isEmpty() && parsedServers.isEmpty()) return null

        val resId = if (logo.isNotEmpty() && !logo.startsWith("http")) {
            drawableIdCache.getOrPut(logo) {
                resources.getIdentifier(logo, "drawable", packageName)
            }
        } else {
            0
        }

        return Channel(
            id = id,
            name = name.ifEmpty { "Channel" },
            logo = logo,
            logoUrl = logoUrl,
            logoResId = resId,
            category = category,
            serverList = serversUrlList,
            servers = parsedServers,
            drmScheme = channelDrmScheme,
            drmLicense = channelDrmLicense,
            keyId = channelKeyId,
            key = channelKey,
            headers = channelHeaders,
            mimeType = channelMime
        )
    }

    private fun parseM3uChannels(playlist: String): List<Channel> {
        val result = ArrayList<Channel>()
        var currentName = ""
        var currentLogo = ""
        var currentCategory = "All"
        var currentDrmScheme = ""
        var currentDrmLicense = ""
        val currentHeaders = LinkedHashMap<String, String>()

        for (rawLine in playlist.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    currentDrmScheme = ""
                    currentDrmLicense = ""
                    currentHeaders.clear()
                    currentName = line.substringAfterLast(',', "").trim()
                    currentLogo = extractM3uAttr(line, "tvg-logo")
                    currentCategory = extractM3uAttr(line, "group-title").ifBlank { "All" }
                    val infUa = extractM3uAttr(line, "http-user-agent").ifBlank { extractM3uAttr(line, "user-agent") }
                    if (infUa.isNotEmpty()) currentHeaders["User-Agent"] = infUa
                    val infRef = extractM3uAttr(line, "http-referrer").ifBlank { extractM3uAttr(line, "referer") }
                    if (infRef.isNotEmpty()) currentHeaders["Referer"] = infRef
                    val infCookie = extractM3uAttr(line, "http-cookie").ifBlank { extractM3uAttr(line, "cookie") }
                    if (infCookie.isNotEmpty()) currentHeaders["Cookie"] = infCookie
                }

                line.startsWith("#KODIPROP:", ignoreCase = true) -> {
                    val prop = line.substringAfter("#KODIPROP:", "").trim()
                    val key = prop.substringBefore('=', "").trim().lowercase()
                    val value = prop.substringAfter('=', "").trim()
                    when (key) {
                        "inputstream.adaptive.license_type" -> {
                            currentDrmScheme = when {
                                value.contains("clearkey", ignoreCase = true) -> "clearkey"
                                value.contains("widevine", ignoreCase = true) -> "widevine"
                                value.contains("playready", ignoreCase = true) -> "playready"
                                else -> value
                            }
                        }
                        "inputstream.adaptive.license_key" -> {
                            currentDrmLicense = value
                        }
                        "inputstream.adaptive.stream_headers",
                        "inputstream.adaptive.manifest_headers",
                        "inputstream.adaptive.play_headers" -> {
                            currentHeaders.putAll(parseHeaderString(value))
                        }
                    }
                }

                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substringAfter("#EXTVLCOPT:", "").trim()
                    val key = opt.substringBefore('=', "").trim().lowercase()
                    val value = opt.substringAfter('=', "").trim().trim('"', '\'')
                    when (key) {
                        "http-user-agent" -> if (value.isNotEmpty()) currentHeaders["User-Agent"] = value
                        "http-referrer", "http-referer" -> if (value.isNotEmpty()) currentHeaders["Referer"] = value
                        "http-origin" -> if (value.isNotEmpty()) currentHeaders["Origin"] = value
                        "http-cookie" -> if (value.isNotEmpty()) currentHeaders["Cookie"] = value
                    }
                }

                line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
                    val jsonStr = line.substringAfter("#EXTHTTP:", "").trim()
                    try {
                        val obj = JSONObject(jsonStr)
                        val iter = obj.keys()
                        while (iter.hasNext()) {
                            val k = iter.next()
                            val v = obj.optString(k, "")
                            if (k.isNotBlank() && v.isNotBlank()) currentHeaders[k] = v
                        }
                    } catch (_: Exception) {
                    }
                }

                !line.startsWith("#") -> {
                    val server = StreamServer(
                        url = line,
                        drmScheme = currentDrmScheme,
                        drmLicense = currentDrmLicense,
                        headers = LinkedHashMap(currentHeaders)
                    )
                    result.add(
                        Channel(
                            id = "${result.size + 1}",
                            name = currentName.ifBlank { "Channel ${result.size + 1}" },
                            logo = currentLogo,
                            logoUrl = currentLogo,
                            category = currentCategory,
                            serverList = listOf(line),
                            servers = listOf(server),
                            drmScheme = currentDrmScheme,
                            drmLicense = currentDrmLicense,
                            headers = LinkedHashMap(currentHeaders)
                        )
                    )
                    currentName = ""
                    currentLogo = ""
                    currentCategory = "All"
                    currentDrmScheme = ""
                    currentDrmLicense = ""
                    currentHeaders.clear()
                }
            }
        }
        return result
    }

    private fun extractM3uAttr(line: String, attrName: String): String {
        val regex = Regex("""$attrName\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun extractDrmScheme(obj: JSONObject): String {
        val direct = obj.optString(
            "drmScheme",
            obj.optString("drm_scheme", obj.optString("drmType", ""))
        ).trim()
        if (direct.isNotEmpty()) return direct
        val drmObj = obj.optJSONObject("drm")
        if (drmObj != null) {
            val nested = drmObj.optString("scheme", drmObj.optString("type", "")).trim()
            if (nested.isNotEmpty()) return nested
            if (drmObj.has("clearkey") || drmObj.has("clearKey")) return "clearkey"
            if (drmObj.has("widevine")) return "widevine"
            if (drmObj.has("playready")) return "playready"
        }
        return ""
    }

    private fun extractDrmLicense(obj: JSONObject): String {
        val direct = obj.optString(
            "drmLicense",
            obj.optString(
                "drm_license",
                obj.optString(
                    "licenseUrl",
                    obj.optString("license", obj.optString("clearKey", obj.optString("clearkey", "")))
                )
            )
        ).trim()
        if (direct.isNotEmpty() && !direct.startsWith("{")) return direct
        if (direct.startsWith("{")) return direct

        val drmObj = obj.optJSONObject("drm")
        if (drmObj != null) {
            val nested = extractDrmLicense(drmObj)
            if (nested.isNotEmpty()) return nested
            val wv = drmObj.optString("widevine", "").trim()
            if (wv.isNotEmpty()) return wv
            val pr = drmObj.optString("playready", "").trim()
            if (pr.isNotEmpty()) return pr
            val ckObj = drmObj.optJSONObject("clearkey") ?: drmObj.optJSONObject("clearKey")
            if (ckObj != null) {
                val ckNested = extractDrmLicense(ckObj)
                if (ckNested.isNotEmpty()) return ckNested
                val pairs = ArrayList<String>()
                val iter = ckObj.keys()
                while (iter.hasNext()) {
                    val kid = iter.next()
                    val k = ckObj.optString(kid, "")
                    if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
                }
                if (pairs.isNotEmpty()) return pairs.joinToString(",")
            }
        }

        // Also support "keys": {"kid": "key"} or "keys": [{"keyId": "...", "key": "..."}]
        val keysObj = obj.optJSONObject("keys")
        if (keysObj != null) {
            val pairs = ArrayList<String>()
            val iter = keysObj.keys()
            while (iter.hasNext()) {
                val kid = iter.next()
                val k = keysObj.optString(kid, "")
                if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
            }
            if (pairs.isNotEmpty()) return pairs.joinToString(",")
        }

        val keysArr = obj.optJSONArray("keys")
        if (keysArr != null) {
            val pairs = ArrayList<String>()
            for (i in 0 until keysArr.length()) {
                val item = keysArr.optJSONObject(i) ?: continue
                val kid = item.optString("keyId", item.optString("kid", ""))
                val k = item.optString("key", item.optString("k", ""))
                if (kid.isNotBlank() && k.isNotBlank()) pairs.add("$kid:$k")
            }
            if (pairs.isNotEmpty()) return pairs.joinToString(",")
        }

        return ""
    }

    private fun extractHeaders(obj: JSONObject): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        for (fieldName in listOf("headers", "httpHeaders", "header")) {
            val raw = obj.opt(fieldName)
            when (raw) {
                is JSONObject -> {
                    val keys = raw.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = raw.optString(k, "")
                        if (k.isNotBlank() && v.isNotBlank()) {
                            headers[k] = v
                        }
                    }
                }
                is JSONArray -> {
                    for (i in 0 until raw.length()) {
                        val entry = raw.optString(i, "")
                        if (entry.isNotBlank()) {
                            headers.putAll(parseHeaderString(entry))
                        }
                    }
                }
                is String -> {
                    if (raw.isNotBlank()) {
                        headers.putAll(parseHeaderString(raw))
                    }
                }
            }
        }
        val ua = extractFirstNonBlank(obj, "userAgent", "user-agent", "User-Agent", "user_agent", "ua")
        if (ua.isNotBlank()) headers["User-Agent"] = ua
        val referer = extractFirstNonBlank(obj, "referer", "Referer", "referrer", "Referrer")
        if (referer.isNotBlank()) headers["Referer"] = referer
        val origin = extractFirstNonBlank(obj, "origin", "Origin")
        if (origin.isNotBlank()) headers["Origin"] = origin
        val cookie = extractFirstNonBlank(obj, "cookie", "Cookie", "cookies")
        if (cookie.isNotBlank()) headers["Cookie"] = cookie
        val auth = extractFirstNonBlank(obj, "authorization", "Authorization", "auth")
        if (auth.isNotBlank()) headers["Authorization"] = auth
        return headers
    }

    private fun extractFirstNonBlank(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            val value = obj.optString(key, "").trim()
            if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun setupCustomSignInViews() {
        cardCustomSignIn.post {
            val density = resources.displayMetrics.density
            val maxCardWidth = (380 * density).toInt()
            val available = (resources.displayMetrics.widthPixels - (40 * density).toInt()).coerceAtLeast(260)
            val targetWidth = minOf(maxCardWidth, available)
            val lp = cardCustomSignIn.layoutParams
            if (lp != null && lp.width != targetWidth) {
                lp.width = targetWidth
                cardCustomSignIn.layoutParams = lp
            }
        }

        btnCustomSignIn.applyTvFocusEffect(1.04f)
        btnCustomSignIn.setOnClickListener {
            onGoogleSignInClicked()
        }
    }

    private fun showCustomSignInOverlay(errorMessage: String? = null) {
        if (isFinishing || isDestroyed) return
        stopAndClosePlayer()
        overlayCustomSignIn.visibility = View.VISIBLE
        overlayCustomSignIn.bringToFront()
        if (::splashOverlay.isInitialized && splashOverlay.visibility == View.VISIBLE) {
            splashOverlay.bringToFront()
        }
        if (!errorMessage.isNullOrBlank()) {
            tvSignInError.text = errorMessage
            tvSignInError.visibility = View.VISIBLE
        } else {
            tvSignInError.visibility = View.GONE
        }
        btnCustomSignIn.post {
            if (overlayCustomSignIn.visibility == View.VISIBLE) {
                btnCustomSignIn.requestFocus()
            }
        }
    }

    private fun hideCustomSignInOverlay() {
        if (!::overlayCustomSignIn.isInitialized) return
        overlayCustomSignIn.visibility = View.GONE
        tvSignInError.visibility = View.GONE
        if (isRunningOnTV() && displayedList.isNotEmpty()) {
            restoreChannelFocusOrFirst()
        }
    }

    private fun setSignInLoading(loading: Boolean) {
        isGoogleSignInLoading = loading
        if (::btnCustomSignIn.isInitialized) {
            btnCustomSignIn.isEnabled = !loading
            btnCustomSignIn.text = if (loading) {
                getString(R.string.signin_signing_in)
            } else {
                getString(R.string.signin_button)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun getOrCreateLegacyGoogleSignInClient(clientId: String): GoogleSignInClient {
        legacyGoogleSignInClient?.let { return it }
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(this, gso).also { legacyGoogleSignInClient = it }
    }

    @Suppress("DEPRECATION")
    private fun launchLegacyGoogleSignIn(clientId: String) {
        try {
            val client = getOrCreateLegacyGoogleSignInClient(clientId)
            legacyGoogleSignInLauncher.launch(client.signInIntent)
        } catch (e: Exception) {
            Log.w("Auth", "Play Services Google Sign-In unavailable on device, trying web OAuth fallback", e)
            launchWebGoogleSignInFallback()
        }
    }

    @Suppress("DEPRECATION")
    private fun handleLegacyGoogleSignInResult(data: Intent?) {
        lifecycleScope.launch {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                    .getResult(ApiException::class.java)
                val idToken = account.idToken
                if (!idToken.isNullOrBlank()) {
                    firebaseAuth.signInWithCredential(
                        GoogleAuthProvider.getCredential(idToken, null)
                    ).await()
                    setSignInLoading(false)
                } else {
                    Log.w("Auth", "Legacy Google Sign-In returned empty idToken; trying web OAuth fallback")
                    launchWebGoogleSignInFallback()
                }
            } catch (e: ApiException) {
                when (e.statusCode) {
                    GoogleSignInStatusCodes.SIGN_IN_CANCELLED,
                    CommonStatusCodes.CANCELED -> {
                        Log.w("Auth", "Legacy Google Sign-In cancelled (code=${e.statusCode})")
                        setSignInLoading(false)
                    }
                    else -> {
                        Log.w("Auth", "Legacy Google Sign-In failed (code=${e.statusCode}); trying web OAuth fallback", e)
                        launchWebGoogleSignInFallback()
                    }
                }
            } catch (e: Exception) {
                Log.w("Auth", "Legacy Google Sign-In error; trying web OAuth fallback", e)
                launchWebGoogleSignInFallback()
            }
        }
    }

    private fun launchWebGoogleSignInFallback() {
        val provider = OAuthProvider.newBuilder("google.com")
            .addCustomParameter("prompt", "select_account")
            .build()
        try {
            firebaseAuth.startActivityForSignInWithProvider(this, provider)
                .addOnSuccessListener {
                    setSignInLoading(false)
                }
                .addOnFailureListener { err ->
                    Log.e("Auth", "Web OAuth Google Sign-In fallback failed", err)
                    setSignInLoading(false)
                    val msg = err.localizedMessage ?: "Google Sign-In failed on this device."
                    tvSignInError.text = if (isRunningOnTV()) {
                        "Google Sign-In could not open on this TV. Make sure a Google account is signed in under TV Settings > Accounts & Sign-In, then retry. ($msg)"
                    } else {
                        msg
                    }
                    tvSignInError.visibility = View.VISIBLE
                }
        } catch (e: Exception) {
            Log.e("Auth", "Could not start Web OAuth fallback", e)
            setSignInLoading(false)
            tvSignInError.text = "Google Sign-In is unavailable on this TV. Please sign in to a Google account in TV Settings and update Google Play Services."
            tvSignInError.visibility = View.VISIBLE
        }
    }

    @Suppress("DEPRECATION")
    private fun attemptAutoSignIn() {
        if (firebaseAuth.currentUser != null) return
        val clientId = try {
            getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return
        }
        if (clientId.isBlank()) return
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        lifecycleScope.launch {
            try {
                val cred = credentialManager.getCredential(this@MainActivity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
            } catch (e: Exception) {
                if (e is GetCredentialProviderConfigurationException ||
                    e is GetCredentialUnsupportedException ||
                    isRunningOnTV()
                ) {
                    try {
                        val account = getOrCreateLegacyGoogleSignInClient(clientId).silentSignIn().await()
                        val idToken = account.idToken
                        if (!idToken.isNullOrBlank()) {
                            firebaseAuth.signInWithCredential(
                                GoogleAuthProvider.getCredential(idToken, null)
                            ).await()
                        }
                    } catch (_: Exception) {
                        // Silent TV sign-in unavailable; interactive button remains visible
                    }
                }
            }
        }
    }

    private fun onGoogleSignInClicked() {
        if (isGoogleSignInLoading) return
        val clientId = try {
            getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            tvSignInError.text = "Google Sign-In configuration missing: default_web_client_id not found"
            tvSignInError.visibility = View.VISIBLE
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        tvSignInError.visibility = View.GONE
        setSignInLoading(true)

        lifecycleScope.launch {
            try {
                val cred = credentialManager.getCredential(this@MainActivity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    setSignInLoading(false)
                } else {
                    setSignInLoading(false)
                    tvSignInError.text = "Unexpected Google credential type. Please try again."
                    tvSignInError.visibility = View.VISIBLE
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                setSignInLoading(false)
            } catch (e: GetCredentialProviderConfigurationException) {
                Log.w("Auth", "Credential Manager provider unavailable (common on Android TV); falling back to Google Sign-In client: ${e.message}")
                launchLegacyGoogleSignIn(clientId)
            } catch (e: GetCredentialUnsupportedException) {
                Log.w("Auth", "Credential Manager unsupported on this device; falling back to Google Sign-In client: ${e.message}")
                launchLegacyGoogleSignIn(clientId)
            } catch (e: NoCredentialException) {
                Log.w("Auth", "Credential Manager found no credentials; falling back to Google Sign-In client: ${e.message}")
                launchLegacyGoogleSignIn(clientId)
            } catch (e: Exception) {
                if (isRunningOnTV()) {
                    Log.w("Auth", "Credential Manager failed on Android TV; falling back to Google Sign-In client", e)
                    launchLegacyGoogleSignIn(clientId)
                } else {
                    Log.e("Auth", "Google Sign-In failed", e)
                    setSignInLoading(false)
                    tvSignInError.text = e.localizedMessage ?: "Sign in failed. Please try again."
                    tvSignInError.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun setupCustomAuthAndSync() {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            if (isFinishing || isDestroyed) return@AuthStateListener
            val user = auth.currentUser
            currentFirebaseUser = user
            if (user == null || user.uid.isBlank()) {
                handleSignedOutUiOnly()
            } else {
                hideCustomSignInOverlay()
                startFirestoreListenersForUser(user)
            }
        }
        authStateListener = listener
        firebaseAuth.addAuthStateListener(listener)

        if (firebaseAuth.currentUser == null) {
            showCustomSignInOverlay()
            updateSubscriptionUiState()
            attemptAutoSignIn()
        }
    }

    private fun startFirestoreListenersForUser(user: FirebaseUser) {
        val uid = user.uid.trim()
        if (uid.isEmpty()) return
        if (activeListenersUid == uid && firestoreListenerJobs.isNotEmpty()) return
        stopFirestoreListeners()
        activeListenersUid = uid
        hasSyncedCloudFavoritesForUid = null
        loadFavoriteChannels(uid)

        val deviceId = backendRepository.resolveDeviceId()

        // Register or refresh the user's cloud profile (no IP collection)
        lifecycleScope.launch {
            val res = backendRepository.registerOrSyncUser()
            res.onFailure { err ->
                Log.w("MiniTvSync", "Profile sync failed: ${err.message}")
            }
        }

        // 1. Observe own UserSubscription document (includes cloud-synced favorites)
        firestoreListenerJobs += lifecycleScope.launch {
            backendRepository.observeUserSubscription(uid)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MiniTvSync", "User subscription stream error", firestoreError ?: error)
                }
                .collect { sub ->
                    currentUserSubscription = sub
                    applyCloudFavoritesFromSubscription(uid, sub)
                    schedulePlanExpiryCheck(sub)
                    updateSubscriptionUiState()
                }
        }

        // 2. Observe global settings/app_config
        firestoreListenerJobs += lifecycleScope.launch {
            backendRepository.observeAppSettings()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MiniTvSync", "Settings stream error", firestoreError ?: error)
                }
                .collect { settings ->
                    currentSettings = settings
                    updateSubscriptionUiState()
                    evaluateAdminPushUpdate()
                    checkAndRefreshFeedsIfChanged()
                }
        }

        // 3. Observe enabled playlists (query aligned with rules: enabled == true)
        firestoreListenerJobs += lifecycleScope.launch {
            backendRepository.observeEnabledPlaylists()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MiniTvSync", "Playlists stream error", firestoreError ?: error)
                }
                .collect { playlists ->
                    currentPlaylists = playlists
                    checkAndRefreshFeedsIfChanged()
                }
        }

        // 4. Observe Security Shield bans (UID or Device ID only — no IP)
        firestoreListenerJobs += lifecycleScope.launch {
            backendRepository.observeActiveBlock(uid, deviceId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MiniTvSync", "Security shield stream error", firestoreError ?: error)
                }
                .collect { block ->
                    activeBlockEntryState = block
                    updateSubscriptionUiState()
                }
        }

        // 5. Observe enabled Custom Pinned Channels (pinned at the top of MiniTV)
        firestoreListenerJobs += lifecycleScope.launch {
            backendRepository.observeEnabledCustomChannels()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w("MiniTvSync", "Custom channels stream error", firestoreError ?: error)
                }
                .collect { customChannels ->
                    currentCustomPinnedChannels = customChannels
                    rebuildCombinedChannelList(showToast = false)
                }
        }
    }

    private fun stopFirestoreListeners() {
        firestoreListenerJobs.forEach { it.cancel() }
        firestoreListenerJobs.clear()
        activeListenersUid = null
    }

    @Suppress("DEPRECATION")
    private fun performSignOut(reasonMessage: String? = null) {
        lifecycleScope.launch {
            withContext(NonCancellable) {
                stopFirestoreListeners()
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                }
                try {
                    val clientId = getString(R.string.default_web_client_id)
                    if (clientId.isNotBlank()) {
                        getOrCreateLegacyGoogleSignInClient(clientId).signOut().await()
                    }
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to sign out legacy Google client: ${e.message}")
                }
                firebaseAuth.signOut()
            }
            if (!isFinishing && !isDestroyed) {
                handleSignedOutUiOnly(reasonMessage)
                Toast.makeText(this@MainActivity, "Signed out", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleSignedOutUiOnly(reasonMessage: String? = null) {
        stopFirestoreListeners()
        currentFirebaseUser = null
        currentUserSubscription = null
        activeBlockEntryState = null
        hasSyncedCloudFavoritesForUid = null
        favoriteChannelKeys.clear()
        if (::adapter.isInitialized) {
            adapter.setFavoriteKeys(emptySet())
        }
        currentPlaylists = emptyList()
        currentCustomPinnedChannels = emptyList()
        fetchedFeedChannels = emptyList()
        currentSettings = AppSettings()
        lastActiveFeedSourceSignature = ""
        lastAppliedFeedSignature = ""
        getSharedPreferences("MiniTvChannelCache", Context.MODE_PRIVATE)
            .edit()
            .remove("cached_raw_feed")
            .apply()
        applyFetchedChannels(emptyList(), showToast = false)
        schedulePlanExpiryCheck(null)
        updateSubscriptionUiState()
        showCustomSignInOverlay(reasonMessage)
    }

    private fun checkAndRefreshFeedsIfChanged() {
        val previousSources = lastActiveFeedSourceSignature
        val newSources = buildFeedSourceSignature()
        if (newSources != previousSources) {
            lastActiveFeedSourceSignature = newSources
            refreshHomeFeed(isManual = false)
        } else if (lastActiveFeedSourceSignature.isEmpty()) {
            lastActiveFeedSourceSignature = newSources
        }
    }

    private fun schedulePlanExpiryCheck(sub: UserSubscription?) {
        expiryRunnable?.let { expiryHandler.removeCallbacks(it) }
        expiryRunnable = null
        scheduledExpireAtMillis = null
        if (sub == null || !sub.hasActivePremium()) return
        val expiresMs = sub.planExpiresAtMillis ?: return
        val delayMs = (expiresMs - System.currentTimeMillis()).coerceAtLeast(1000L)
        if (delayMs > 86_400_000L * 30L) return
        scheduledExpireAtMillis = expiresMs
        val runnable = Runnable {
            if (!isFinishing && !isDestroyed) {
                updateSubscriptionUiState()
            }
        }
        expiryRunnable = runnable
        expiryHandler.postDelayed(runnable, delayMs)
    }

    private fun activeBlockEntry(): BlockedDevice? {
        val entry = activeBlockEntryState ?: return null
        return if (entry.isCurrentlyBlocked()) entry else null
    }

    private fun isDeviceBanned(): Boolean {
        return activeBlockEntry() != null
    }

    private fun isAccessAllowed(): Boolean {
        if (currentFirebaseUser == null) return false
        if (isDeviceBanned()) return false
        if (!currentSettings.lockEnabled) return true
        return currentUserSubscription?.hasActivePremium() == true
    }

    private fun updateNoticeBannerVisibility() {
        if (!::noticeTickerContainer.isInitialized || !::tvAdminNotice.isInitialized) return
        val shouldShow = !isFullscreen &&
            currentFirebaseUser != null &&
            currentSettings.noticeEnabled &&
            currentSettings.noticeText.isNotBlank()
        if (shouldShow) {
            noticeTickerContainer.visibility = View.VISIBLE
            tvAdminNotice.setHeadlineText(currentSettings.noticeText)
            if (vNoticeLiveDot.animation == null) {
                val pulse = android.view.animation.AlphaAnimation(1.0f, 0.25f).apply {
                    duration = 700L
                    repeatMode = android.view.animation.Animation.REVERSE
                    repeatCount = android.view.animation.Animation.INFINITE
                }
                vNoticeLiveDot.startAnimation(pulse)
            }
        } else {
            tvAdminNotice.stopScrolling()
            vNoticeLiveDot.clearAnimation()
            noticeTickerContainer.visibility = View.GONE
        }
    }

    private fun stopAndClosePlayer() {
        if (!::playerContainer.isInitialized) return
        player?.stop()
        player?.clearMediaItems()
        playerContainer.visibility = View.GONE
        isFullscreen = false

        headerLayout.visibility = View.VISIBLE
        categoryScrollView.visibility = if (categoryContainer.childCount > 0) View.VISIBLE else View.GONE
        updateNoticeBannerVisibility()
        swipeRefreshLayout.visibility = View.VISIBLE
        swipeRefreshLayout.isEnabled = true
        rvChannels.visibility = View.VISIBLE

        requestedOrientation = if (isRunningOnTV()) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        if (::adapter.isInitialized) {
            adapter.setSelected(-1)
        }
        currentResizeModeIndex = 0
        playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        hideGestureIndicatorImmediately()
        resetPlayerBrightness()
        hideSystemUI(false)
        setupSystemWindowInsets()
    }

    private fun updateSubscriptionUiState() {
        if (isFinishing || isDestroyed) return
        val accessAllowed = isAccessAllowed()

        if (::adapter.isInitialized) {
            adapter.setChannelsLocked(!accessAllowed)
        }

        updateNoticeBannerVisibility()
        updateDrawerUiState()

        if (!accessAllowed && ::playerContainer.isInitialized && playerContainer.visibility == View.VISIBLE) {
            stopAndClosePlayer()
            if (currentFirebaseUser != null) {
                showAccessRestrictedDialog(currentSelectedChannel?.name)
            }
        }
    }

    private fun showAccessRestrictedDialog(lockedChannelName: String? = null) {
        if (isFinishing || isDestroyed) return
        if (currentFirebaseUser == null) {
            showCustomSignInOverlay()
            return
        }
        val block = activeBlockEntry()
        val title = if (block != null) "Account Blocked" else "Channel Locked"
        val message = when {
            block != null -> {
                val reason = block.reason.ifBlank { "Blocked by administrator." }
                "Your account or device is currently blocked.\n\nReason: $reason"
            }
            !lockedChannelName.isNullOrBlank() -> {
                "\"$lockedChannelName\" is currently locked. Please contact the admin to activate your account."
            }
            else -> {
                "Channels are currently locked. Please contact the admin to activate your account."
            }
        }
        AlertDialog.Builder(this, com.google.android.material.R.style.Theme_Material3_Dark_Dialog_Alert)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }
}