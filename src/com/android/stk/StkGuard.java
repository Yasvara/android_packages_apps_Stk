/*
 * Copyright (C) 2026 The Yasvara Project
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

package com.android.stk;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

import com.android.internal.telephony.cat.AppInterface;
import com.android.internal.telephony.cat.CatCmdMessage;
import com.android.internal.telephony.cat.CatLog;
import com.android.internal.telephony.cat.CatResponseMessage;
import com.android.internal.telephony.cat.CatService;
import com.android.internal.telephony.cat.ResultCode;

/**
 * SIM toolkit is opt-in. While off, the card's proactive commands never reach the UI:
 * StkAppService stays stopped and commands that wait on the terminal are answered here
 * so the card closes its session instead of retrying.
 */
final class StkGuard {
    private static final String LOG_TAG = StkGuard.class.getSimpleName();

    static final String KEY_ENABLED = "yasvara_sim_toolkit_enabled";

    private StkGuard() {}

    static boolean isEnabled(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), KEY_ENABLED, 0) != 0;
    }

    static void reject(Intent intent) {
        CatCmdMessage cmd = intent.getParcelableExtra(StkAppService.STK_CMD);
        if (cmd == null) {
            return;
        }

        ResultCode code;
        switch (cmd.getCmdType()) {
            case DISPLAY_TEXT:
            case SELECT_ITEM:
            case GET_INPUT:
            case GET_INKEY:
            case LAUNCH_BROWSER:
            case PLAY_TONE:
                code = ResultCode.UICC_SESSION_TERM_BY_USER;
                break;
            case SET_UP_CALL:
            case OPEN_CHANNEL:
                code = ResultCode.USER_NOT_ACCEPT;
                break;
            default:
                // Already answered by CatService, or informational only.
                return;
        }

        int slotId = intent.getIntExtra(StkAppService.SLOT_ID, 0);
        AppInterface cat = CatService.getInstance(slotId);
        if (cat == null) {
            return;
        }
        CatLog.d(LOG_TAG, "reject " + cmd.getCmdType() + " slot " + slotId + " -> " + code);
        CatResponseMessage res = new CatResponseMessage(cmd);
        res.setResultCode(code);
        res.setConfirmation(false);
        cat.onCmdResponse(res);
    }
}
