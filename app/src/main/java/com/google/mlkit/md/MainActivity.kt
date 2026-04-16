/*
 * Copyright 2020 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.mlkit.md

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate

/** Entry activity to select the detection mode. */
class MainActivity : AppCompatActivity() {

    private var pendingLiveLaunch = false

    override fun onCreate(bundle: Bundle?) {
        super.onCreate(bundle)

        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true)
        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.mode_odt_live).setOnClickListener {
            launchMode(getString(R.string.mode_odt_live_title)) {
                if (Utils.allPermissionsGranted(this)) {
                    openLiveMode()
                } else {
                    pendingLiveLaunch = true
                    Utils.requestRuntimePermissions(this)
                }
            }
        }
        findViewById<View>(R.id.mode_odt_static).setOnClickListener {
            launchMode(getString(R.string.mode_odt_static_title)) {
                Utils.openImagePicker(this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!Utils.allPermissionsGranted(this)) {
            Utils.requestRuntimePermissions(this)
        } else if (pendingLiveLaunch) {
            pendingLiveLaunch = false
            openLiveMode()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == Utils.REQUEST_CODE_PHOTO_LIBRARY &&
            resultCode == Activity.RESULT_OK &&
            data != null
        ) {
            val intent = Intent(this, StaticObjectDetectionActivity::class.java)
            intent.data = data.data
            startActivity(intent)
        } else {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != Utils.REQUEST_CODE_CAMERA_PERMISSION) {
            return
        }

        val granted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        if (granted && pendingLiveLaunch) {
            pendingLiveLaunch = false
            openLiveMode()
        } else if (!granted) {
            pendingLiveLaunch = false
            Toast.makeText(this, "Camera permission is required for live detection", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchMode(label: String, action: () -> Unit) {
        Toast.makeText(this, "Opening $label", Toast.LENGTH_SHORT).show()
        try {
            action()
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Failed to open screen: ${e.javaClass.simpleName}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun openLiveMode() {
        startActivity(Intent(this, LiveObjectDetectionActivity::class.java))
    }
}
