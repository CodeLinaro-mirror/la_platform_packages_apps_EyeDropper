/*
 * Copyright (C) 2026 The Android Open Source Project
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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.util.InputHelper
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DesktopDisplayListenerTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)

    @BindValue val mockInputHelper = mock<InputHelper>()

    @Inject
    lateinit var listener: DesktopDisplayListener

    private val onAbortMock = mock<(() -> Unit)>()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun onDisplayChanged_doesNotAbort() {
        listener.initialize(onAbortMock)
        listener.onDisplayChanged(0)
        verify(onAbortMock, never()).invoke()
    }
}
