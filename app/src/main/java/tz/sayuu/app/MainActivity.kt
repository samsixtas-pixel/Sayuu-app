package tz.sayuu.app

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import tz.sayuu.app.data.SessionManager
import tz.sayuu.app.ui.common.FloatingOvalNavigationView

class MainActivity : AppCompatActivity() {

    private var lastBackPressMs = 0L

    private val floatingNavDestinations = setOf(
        R.id.mwanzoFragment,
        R.id.watejaFragment,
        R.id.kusanyaFragment,
        R.id.ripotiFragment,
        R.id.settingsFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        val session = SessionManager(this)
        AppCompatDelegate.setDefaultNightMode(session.themeMode)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val mainRoot = findViewById<View>(R.id.main)
        val navHostContainer = findViewById<View>(R.id.nav_host_fragment)
        val floatingNav = findViewById<FloatingOvalNavigationView>(R.id.floating_nav)
        val navBaseBottomMargin = resources.getDimensionPixelSize(R.dimen.floating_nav_bottom_margin)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHost.navController

        floatingNav.setOnTabSelectedListener { destId ->
            if (navController.currentDestination?.id == destId) return@setOnTabSelectedListener
            val opts = NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setEnterAnim(R.anim.milkflow_enter)
                .setExitAnim(R.anim.milkflow_exit)
                .setPopEnterAnim(R.anim.milkflow_enter)
                .setPopExitAnim(R.anim.milkflow_exit)
                .setPopUpTo(R.id.mwanzoFragment, inclusive = false, saveState = true)
                .build()
            navController.navigate(destId, null, opts)
        }

        floatingNav.setOnCollectClickListener {
            if (navController.currentDestination?.id != R.id.newCollectionFragment) {
                val opts = NavOptions.Builder()
                    .setEnterAnim(R.anim.milkflow_enter)
                    .setExitAnim(R.anim.milkflow_exit)
                    .setPopEnterAnim(R.anim.milkflow_enter)
                    .setPopExitAnim(R.anim.milkflow_exit)
                    .build()
                navController.navigate(R.id.newCollectionFragment, null, opts)
            }
        }

        var isRootScreen = false
        ViewCompat.setOnApplyWindowInsetsListener(mainRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            mainRoot.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)

            val imeVisible = ime.bottom > systemBars.bottom
            floatingNav.visibility = if (isRootScreen && !imeVisible) View.VISIBLE else View.GONE

            val lp = floatingNav.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = navBaseBottomMargin + systemBars.bottom
            floatingNav.layoutParams = lp

            if (isRootScreen && !imeVisible) {
                navHostContainer.setPadding(0, 0, 0, systemBars.bottom)
            } else {
                navHostContainer.setPadding(0, 0, 0, maxOf(systemBars.bottom, ime.bottom))
            }
            WindowInsetsCompat.CONSUMED
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            isRootScreen = destination.id in floatingNavDestinations
            if (isRootScreen) {
                floatingNav.setSelectedDestination(destination.id, animate = true)
            }
            ViewCompat.requestApplyInsets(mainRoot)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val currentId = navController.currentDestination?.id
                when {
                    currentId == R.id.mwanzoFragment -> {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressMs < 2000L) {
                            finish()
                        } else {
                            lastBackPressMs = now
                            Toast.makeText(this@MainActivity, getString(R.string.press_back_exit), Toast.LENGTH_SHORT).show()
                        }
                    }
                    currentId in floatingNavDestinations -> {
                        val opts = NavOptions.Builder()
                            .setPopUpTo(R.id.mwanzoFragment, inclusive = false, saveState = true)
                            .setRestoreState(true)
                            .setLaunchSingleTop(true)
                            .build()
                        navController.navigate(R.id.mwanzoFragment, null, opts)
                    }
                    currentId == R.id.welcomeFragment || currentId == R.id.splashFragment -> {
                        finish()
                    }
                    else -> {
                        if (!navController.navigateUp()) {
                            finish()
                        }
                    }
                }
            }
        })
    }
}
