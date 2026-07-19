package com.mustafasaricay.campaigntrack.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.mustafasaricay.campaigntrack.ui.navigation.CampaignTrackNavHost
import com.mustafasaricay.campaigntrack.ui.theme.CampaignTrackTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CampaignTrackTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    CampaignTrackNavHost()
                }
            }
        }
    }
}
