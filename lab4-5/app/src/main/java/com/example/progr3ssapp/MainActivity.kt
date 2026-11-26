package com.example.progr3ssapp

import android.Manifest
import android.animation.ObjectAnimator
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withStarted
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.example.progr3ssapp.databinding.ActivityMainBinding
import com.example.progr3ssapp.network.AuthRepository
import com.example.progr3ssapp.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    // A helyi hálózati engedélykérés eredménye (a launchert még az onCreate előtt regisztrálni kell)
    private val requestLocalNetworkPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) {
                Toast.makeText(
                    this,
                    R.string.local_network_permission_required,
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 1. A splash screen telepítése a super.onCreate() ELŐTT
        //    (ez állítja át a témát a postSplashScreenTheme-re, amit az AppCompat igényel)
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Csak valódi indításkor kérjük: forgatás után ne jelenjen meg újra a dialógus
        if (savedInstanceState == null) {
            requestLocalNetworkPermissionIfNeeded()
        }

        // 2. A splash látható marad, amíg a kezdeti betöltés (tokenfrissítés) tart.
        //    Csak valódi indításkor várunk: forgatás utáni újraépítéskor nincs splash,
        //    ott a gráfot azonnal, szinkron módon állítjuk be.
        var isLoading = savedInstanceState == null
        splashScreen.setKeepOnScreenCondition { isLoading }

        // 3. Egyedi fade-out animáció kilépéskor
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            val view = splashScreenViewProvider.view
            ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0f).apply {
                duration = 500L
                interpolator = AccelerateDecelerateInterpolator()
                doOnEnd { splashScreenViewProvider.remove() }
                start()
            }
        }

        enableEdgeToEdge()

        // Binding a setContentView(R.layout...) helyett
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        applyWindowInsets()

        // NavController a NavHostFragment-ből
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        if (savedInstanceState == null) {
            // Valódi indítás: a tokent frissítjük, és csak az eredmény után választunk kezdőképernyőt.
            // Minden ág (hiba, időtúllépés is) setGraph-ot és isLoading = false-t hív,
            // így a splash nem akadhat el. Kivétel a megszakítás (Activity megsemmisül,
            // pl. forgatás): ilyenkor a CancellationException továbbdobódik, és az új
            // Activity a szinkron ágon állítja be a gráfot.
            lifecycleScope.launch {
                val startDestination = try {
                    resolveStartDestination()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    R.id.loginFragment
                }
                // Háttérbe tett appnál a navigáció elveszne (mentett állapot), ezért megvárjuk a STARTED állapotot
                lifecycle.withStarted { setNavGraph(startDestination) }
                isLoading = false
            }
        } else {
            // Forgatás után a setGraph() a NavController elmentett back stackjét állítja vissza.
            setNavGraph(
                if (SessionManager.getInstance(this).isLoggedIn) R.id.homeFragment else R.id.loginFragment
            )
        }

        // Felső szintű képernyők: ezeken nincs "vissza" nyíl a toolbaron.
        // A Login is ide tartozik, különben értelmetlen vissza nyíl jelenne meg rajta.
        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.loginFragment, R.id.homeFragment, R.id.profileFragment)
        )
        setupActionBarWithNavController(navController, appBarConfiguration)

        setupBottomNav()
    }

    /** Ha van érvényes refresh token, a Home-on indulunk, különben a Login-on. */
    private suspend fun resolveStartDestination(): Int {
        val session = SessionManager.getInstance(this)
        val refreshToken = session.refreshToken
        if (refreshToken.isNullOrEmpty()) {
            session.clear()
            return R.id.loginFragment
        }
        val tokens = AuthRepository().refresh(refreshToken).getOrNull()
        val newAccess = tokens?.accessToken
        val newRefresh = tokens?.refreshToken
        if (!newAccess.isNullOrBlank() && !newRefresh.isNullOrBlank()) {
            // A szerver minden frissítésnél új párost ad, a réginek vége, ezért mindig mentjük
            // (megszakított coroutine esetén is, különben a forgatás után elveszne az új pár)
            session.saveSession(newAccess, newRefresh, session.userId, session.email, session.username)
            currentCoroutineContext().ensureActive()
            return R.id.homeFragment
        }
        // A refresh() a megszakítást (CancellationException) is Result.failure-be csomagolja,
        // ezért itt külön ellenőrizzük: megszakításkor nem szabad kijelentkeztetni
        currentCoroutineContext().ensureActive()
        session.clear()
        return R.id.loginFragment
    }

    private fun setNavGraph(startDestination: Int) {
        val navGraph = navController.navInflater.inflate(R.navigation.nav_graph)
        navGraph.setStartDestination(startDestination)
        navController.setGraph(navGraph, null)
    }

    private fun setupBottomNav() {
        // Összeköti a menüt a NavControllerrel (a kijelölt fül követi az aktuális képernyőt)
        binding.bottomNav.setupWithNavController(navController)

        // A beépített kattintáskezelő a gráf kezdőpontjáig (loginFragment) ürítené a back stacket,
        // de az belépés után már nincs rajta, így minden fülváltás új képernyőt rakna a stackre.
        // Ezért a homeFragment-ig ürítünk (ugyanaz a recept, mint a Compose-os MainGraph-nál).
        binding.bottomNav.setOnItemSelectedListener { item ->
            navController.navigate(item.itemId, null, navOptions {
                // Nem mentjük/állítjuk vissza a fülek állapotát, mert kijelentkezés után
                // az előző felhasználó képernyői maradnának meg
                popUpTo(R.id.homeFragment)
                launchSingleTop = true // nem rak egymásra két ugyanolyan fület
            })
            true
        }

        // Az alsó menü elrejtése Login és Register alatt
        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.loginFragment, R.id.registerFragment ->
                    binding.bottomNav.visibility = View.GONE
                else -> binding.bottomNav.visibility = View.VISIBLE
            }
            // Az alsó térköz a menü láthatóságától függ (lásd applyWindowInsets)
            ViewCompat.requestApplyInsets(binding.root)
        }
    }
    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            // Látható alsó menünél a BottomNavigationView maga kerüli ki a navigációs sávot,
            // rejtett menünél (Login/Register) a gyökér tolja feljebb a tartalmat
            val bottom = if (binding.bottomNav.isVisible) 0 else maxOf(bars.bottom, ime.bottom)
            view.setPadding(bars.left, bars.top, bars.right, bottom)
            // A felső és oldalsó részt már kezeltük, csak az alsót adjuk tovább a gyerekeknek
            insets.inset(bars.left, bars.top, bars.right, 0)
        }
    }

    private fun requestLocalNetworkPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN && // API 37+
            checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestLocalNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
    }

    // A toolbar "vissza" nyila (pl. Register -> Login)
    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
}
