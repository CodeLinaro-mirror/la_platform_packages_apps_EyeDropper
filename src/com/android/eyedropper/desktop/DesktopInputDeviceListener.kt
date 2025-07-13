/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.eyedropper.desktop

import android.hardware.input.InputManager.InputDeviceListener
import com.android.eyedropper.util.InputHelper
import com.android.internal.annotations.VisibleForTesting
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Encapsulate logic to create listener for aborting EyeDropper if both keyboard and mouse removed,
 * since both are are required for accessibility. Need to persist cache of mice/kb IDs by the time
 * that onInputDeviceRemove is called because getInputDevice(<that id>) is null by then.
 * Thread-safety relies on being registered on main thread.
 */
@Singleton
class DesktopInputDeviceListener @Inject constructor(private val inputHelper: InputHelper) :
    InputDeviceListener
{
    private var abortCallback: (() -> Unit)? = null

    // Expand visibility to allow precise tracking of state in DesktopInputDeviceListenerTest,
    // rather than only being able to assert empty (by checking abort() was called).
    @VisibleForTesting val pointerIds = mutableSetOf<Int>()
    @VisibleForTesting val keyboardIds = mutableSetOf<Int>()

    fun initialize(abortCallback: () -> Unit) {
        this.abortCallback = abortCallback
        pointerIds.clear() // because singleton, ensure no stale IDs on each invocation
        keyboardIds.clear()
        inputHelper.getInputDeviceIds().forEach {
            if (inputHelper.isMouse(it)) {
                pointerIds.add(it)
            } else if (inputHelper.isFullKeyboard(it)) {
                keyboardIds.add(it)
            }
        }
    }

    /**
     * Addition of a device, even mice/keyboard can never cause a state change since we only factor
     * the initial set of devices at launch. A device addition or change would only induce a
     * change if we went from having not having a mouse or keyboard to having both; but if that
     * initial condition were true, then we would have never entered desktop UX in the first place.
     */
    override fun onInputDeviceAdded(deviceId: Int) {}

    override fun onInputDeviceChanged(deviceId: Int) {}

    /**
     * We abort pixel selection only when neither an active keyboard nor mouse are present, with
     * the goal of minimizing disruption. Note that a desktop can have multiple pointer devices.
     */
    override fun onInputDeviceRemoved(deviceId: Int) {
        pointerIds.remove(deviceId)
        keyboardIds.remove(deviceId)

        if (pointerIds.isEmpty() && keyboardIds.isEmpty()) {
            abortCallback?.invoke()
        }
    }
}
