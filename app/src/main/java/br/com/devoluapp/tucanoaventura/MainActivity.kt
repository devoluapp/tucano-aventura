package br.com.devoluapp.tucanoaventura

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import br.com.devoluapp.tucanoaventura.databinding.ActivityMainBinding
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

class MainActivity : AppCompatActivity(), GameView.GameListener {
    private lateinit var binding: ActivityMainBinding
    private var interstitialAd: InterstitialAd? = null
    private var isAdLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        MobileAds.initialize(this) {}

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val adRequest = AdRequest.Builder().build()
        binding.adView.loadAd(adRequest)

        binding.gameView.setGameListener(this)
        loadInterstitialAd()
    }

    override fun onPause() {
        super.onPause()
        binding.gameView.pause()
    }

    override fun onResume() {
        super.onResume()
        binding.gameView.resume()
    }

    fun loadInterstitialAd() {
        if (interstitialAd != null || isAdLoading) return
        isAdLoading = true
        val adRequest = AdRequest.Builder().build()
        InterstitialAd.load(
            this,
            "ca-app-pub-7659328690221350/2083193963",
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isAdLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isAdLoading = false
                }
            }
        )
    }

    fun showInterstitialAd(restartGame: Boolean) {
        val ad = interstitialAd
        if (ad != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    interstitialAd = null
                    loadInterstitialAd()
                    if (restartGame) {
                        binding.gameView.resetGame()
                        binding.gameView.resume()
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    interstitialAd = null
                    if (restartGame) {
                        binding.gameView.resetGame()
                        binding.gameView.resume()
                    }
                }
            }
            ad.show(this)
        } else {
            if (restartGame) {
                binding.gameView.resetGame()
                binding.gameView.resume()
            }
            loadInterstitialAd()
        }
    }

    override fun onGameOver() {
        runOnUiThread {
            showInterstitialAd(true)
        }
    }

    override fun onMilestone() {
        runOnUiThread {
            showInterstitialAd(false)
        }
    }
}
