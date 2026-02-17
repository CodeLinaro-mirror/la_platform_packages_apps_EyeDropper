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

package com.android.eyedropper

import androidx.compose.ui.geometry.Offset
import org.mockito.ArgumentMatchers

// This is the official workaround to value classes in Kotlin. See
// https://github.com/mockito/mockito-kotlin/issues/445#issuecomment-2198649648.
fun anyOffset(): Offset {
    val boxImpls = Offset::class.java.declaredMethods.filter {
        it.name == "box-impl" && it.parameterCount == 1
    }
    require(boxImpls.size == 1) // sanity check

    val boxImpl = boxImpls.first()
    val boxedType = boxImpl.parameters[0].type

    return boxImpl.invoke(null, ArgumentMatchers.any(boxedType)) as Offset
}
