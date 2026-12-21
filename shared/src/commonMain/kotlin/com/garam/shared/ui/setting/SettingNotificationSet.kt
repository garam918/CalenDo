package com.garam.shared.ui.setting

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.garam.shared.data.AppPreferences
import com.garam.shared.notification.NotificationTimeFormat
import com.garam.shared.notification.NotificationType
import com.garam.shared.notification.NotificationTypeState
import com.garam.shared.notification.PermissionRestoreTracker
import com.garam.shared.notification.PermissionStatus
import com.garam.shared.notification.createAlarmeePlatformConfiguration
import com.garam.shared.notification.rememberPermissionHandler
import com.garam.shared.platform
import com.garam.shared.util.resources.colorGray0
import com.garam.shared.util.resources.colorGray10
import com.garam.shared.util.resources.colorGray100
import com.garam.shared.util.resources.colorGray30
import com.garam.shared.util.resources.colorGray60
import com.garam.shared.util.resources.colorGray80
import com.garam.shared.util.resources.fontFamily
import com.garam.shared.util.resources.mainBackgroundColor
import com.garam.shared.util.resources.mainColor
import com.garam.shared.util.resources.subColor
import com.garam.shared.util.uiComponent.CustomTimePicker
import com.garam.todolist.Res
import com.garam.todolist.setting_next_icon
import com.tweener.alarmee.AlarmeeService
import com.tweener.alarmee.model.Alarmee
import com.tweener.alarmee.model.AndroidNotificationConfiguration
import com.tweener.alarmee.model.AndroidNotificationPriority
import com.tweener.alarmee.model.IosNotificationConfiguration
import com.tweener.alarmee.model.RepeatInterval
import com.tweener.alarmee.rememberAlarmeeService
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi

@OptIn(ExperimentalUuidApi::class)
@Composable
fun SettingNotificationSettingScreen(viewModel: SettingViewModel, onBackClick: () -> Unit) {

    val scope = rememberCoroutineScope()

    var isNotificationGrantedStatus by remember { mutableStateOf(PermissionStatus.NOT_DETERMINED) }

    // OS 수준 앱 알림 허용 여부와 정확한 알람 권한은 각각 확인한다.
    var notificationsAllowed by remember { mutableStateOf(true) }
    var canScheduleExactAlarms by remember { mutableStateOf(true) }

    // 스위치는 저장된 활성 상태를 표시한다.
    var todoState by remember { mutableStateOf(viewModel.notificationState(NotificationType.TODO)) }
    var planState by remember { mutableStateOf(viewModel.notificationState(NotificationType.PLAN)) }

    fun updateState(state: NotificationTypeState, type: NotificationType) {
        when (type) {
            NotificationType.TODO -> todoState = state
            NotificationType.PLAN -> planState = state
        }
    }

    fun reloadStates() {
        todoState = viewModel.notificationState(NotificationType.TODO)
        planState = viewModel.notificationState(NotificationType.PLAN)
    }

    val permissionHandler = rememberPermissionHandler { isGranted ->
        isNotificationGrantedStatus = isGranted
    }

    // 화면 진입/복귀마다 재예약하지 않고, 권한이 false -> true 로 복구됐을 때만 동기화한다.
    val permissionRestoreTracker = remember { PermissionRestoreTracker() }

    suspend fun refreshSystemStatus() {
        isNotificationGrantedStatus = permissionHandler.checkPermissionStatus()
        notificationsAllowed = permissionHandler.areNotificationsEnabled()
        canScheduleExactAlarms = permissionHandler.canScheduleExactAlarms()

        // 시스템 설정에서 알림(또는 정확한 알람)을 다시 허용하고 돌아오면 켜진 유형만 예약에 반영한다.
        val restored = permissionRestoreTracker.shouldSyncOnResume(notificationsAllowed, canScheduleExactAlarms)
        if (platform() != "iOS" && restored) {
            viewModel.syncNotifications(notificationsAllowed = true)
        }
        reloadStates()
    }

    // ON_RESUME 은 최초 컴포지션과 매 복귀 시 모두 호출된다.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch {
            refreshSystemStatus()
        }
    }

    var pushNotificationTimeSettingBottomSheet by remember { mutableStateOf(false) }

    var customTimeType by remember { mutableStateOf("Todo") }

    val alarmService : AlarmeeService = rememberAlarmeeService(
        platformConfiguration = createAlarmeePlatformConfiguration()
    )

    fun onTimeSelected(typeName: String, time: String) {
        val type = NotificationType.from(typeName) ?: return
        val state = viewModel.updateNotificationTime(type, time, notificationsAllowed) ?: return
        updateState(state, type)
        // iOS 는 기존 Alarmee 예약 흐름을 유지한다.
        if (platform() == "iOS") setNotification(alarmService, type.typeName, state.timeText)
    }

    fun onEnabledChanged(typeName: String, enabled: Boolean) {
        val type = NotificationType.from(typeName) ?: return
        updateState(viewModel.setNotificationEnabled(type, enabled, notificationsAllowed), type)
    }

    PushNotificationTimeBottomSheet(
        type = customTimeType,
        openBottomSheet = pushNotificationTimeSettingBottomSheet,
        onDismiss = {
            pushNotificationTimeSettingBottomSheet = false

        },
        onSave = { type, time ->
            onTimeSelected(type, time)
        }
    )



    Column(modifier = Modifier.background(color = mainBackgroundColor).fillMaxSize()) {

        SettingTopBar("푸시 알림 설정", onBackClick = {
            onBackClick()
        })

        Spacer(modifier = Modifier.height(35.dp))

        Row(
            modifier = Modifier.fillMaxWidth()
            .clickable(true, onClick = {
                if (platform() == "iOS") {

                    when (isNotificationGrantedStatus) {
                        PermissionStatus.GRANTED -> permissionHandler.openAppSettings()
                        PermissionStatus.NOT_DETERMINED -> permissionHandler.askPermission()
                        PermissionStatus.DENIED -> permissionHandler.openAppSettings()
                    }
                } else permissionHandler.openAppSettings()

            }), verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "푸시알림을 받으려면 휴대폰 알림을 켜주세요",
                fontFamily = fontFamily(),
                fontSize = 12.sp,
                color = subColor,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.weight(1f).padding(start = 10.dp)
            )
            IconButton(onClick = {
                if (platform() == "iOS") {

                    when (isNotificationGrantedStatus) {
                        PermissionStatus.GRANTED -> permissionHandler.openAppSettings()
                        PermissionStatus.NOT_DETERMINED -> permissionHandler.askPermission()
                        PermissionStatus.DENIED -> permissionHandler.openAppSettings()
                    }
                } else permissionHandler.openAppSettings()

            }, modifier = Modifier.wrapContentSize()) {

                Icon(
                    painter = painterResource(Res.drawable.setting_next_icon),
                    contentDescription = ""
                )

            }
        }

        HorizontalDivider(modifier = Modifier.height(1.dp), color = colorGray100.copy(alpha = 0.1f))

        if (platform() != "iOS" && !notificationsAllowed) {
            NotificationStatusMessage(
                text = "앱 알림이 차단되어 있어요. 설정에서 알림을 허용하면 켜둔 알림이 다시 예약돼요.",
                onClick = { permissionHandler.openAppSettings() }
            )
        } else if (platform() != "iOS" && !canScheduleExactAlarms) {
            NotificationStatusMessage(
                text = "정확한 알람 권한이 없어 알림이 조금 늦게 올 수 있어요. 눌러서 권한을 허용해 주세요.",
                onClick = { permissionHandler.openExactAlarmSettings() }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        DrawNotificationMenu(
            type = "Todo", state = todoState,
            onEnabledChange = { enabled -> onEnabledChanged("Todo", enabled) },
            onPresetTimeClick = { time -> onTimeSelected("Todo", time) },
            onCustomTimeClick = { type ->
                customTimeType = type
                pushNotificationTimeSettingBottomSheet = true
            })

        Spacer(modifier = Modifier.height(10.dp))

        DrawNotificationMenu(
            type = "Plan", state = planState,
            onEnabledChange = { enabled -> onEnabledChanged("Plan", enabled) },
            onPresetTimeClick = { time -> onTimeSelected("Plan", time) },
            onCustomTimeClick = { type ->
                customTimeType = type
                pushNotificationTimeSettingBottomSheet = true
            })

//        Spacer(modifier = Modifier.height(10.dp))

//        DrawNotificationMenu(type = "Plan", savedTime = savedPlanNotiTime.toString(),
//            onCustomTimeClick = { type ->
//                customTimeType = type
//                pushNotificationTimeSettingBottomSheet = true
//            })


    }
}

@Composable
private fun NotificationStatusMessage(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontFamily = fontFamily(),
        fontSize = 12.sp,
        color = colorGray60,
        fontWeight = FontWeight.Normal,
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

/** 프리셋 칩 인덱스. 저장된 시간을 정규화해 비교하므로 `오전 9:00` 도 `오전 9시` 칩으로 표시된다. */
internal fun notificationPresetIndex(timeText: String): Int =
    when (NotificationTimeFormat.normalize(timeText)) {
        "오전 09:00" -> 0
        "오후 12:00" -> 1
        "오후 09:00" -> 2
        else -> 3
    }

@Composable
fun DrawNotificationMenu(
    type: String,
    state: NotificationTypeState,
    onEnabledChange: (Boolean) -> Unit,
    onPresetTimeClick: (String) -> Unit,
    onCustomTimeClick: (String) -> Unit,
) {

    val timeDefaultButtonModifier = Modifier
        .wrapContentSize()
        .clip(shape = RoundedCornerShape(size = 30.dp))
        .border(width = 1.dp, color = colorGray30, shape = RoundedCornerShape(size = 30.dp))
        .background(color = Color.White)

    val timeSelectedButtonModifier = Modifier
        .wrapContentSize()
        .background(color = Color.Black, shape = RoundedCornerShape(30.dp))

    // 저장된 활성 상태와 시간에서만 파생한다(시간 문자열 유무로 스위치를 판단하지 않는다).
    val isChecked = state.enabled
    val savedNotificationTime = state.timeText
    val selectedIndex = notificationPresetIndex(savedNotificationTime)

    Column(
        modifier = Modifier.fillMaxWidth()
            .background(color = Color.White, shape = RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {


        Row(modifier = Modifier.fillMaxWidth()) {

            Column(modifier = Modifier.weight(1f)) {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = when (type) {
                            "Todo" -> "할일 알림"
                            "Plan" -> "일정 알림"
                            else -> "할일 알림"
                        },
                        fontFamily = fontFamily(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Normal,
                        color = colorGray100
                    )

                    if (isChecked && savedNotificationTime.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = savedNotificationTime,
                            color = colorGray100.copy(alpha = 0.6f),
                            fontFamily = fontFamily(),
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = when (type) {
                        "Todo" -> "오늘 해야하는 할일을 미리 알려드려요"
                        "Plan" -> "등록된 일정을 미리 알려드려요"
                        else -> "오늘 해야하는 할일을 미리 알려드려요"
                    },
                    fontFamily = fontFamily(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = colorGray60
                )

            }

            Switch(
                onCheckedChange = { checked ->
                    // 켜면 마지막 유효 시간으로 예약, 끄면 false 를 먼저 저장한 뒤 예약 취소
                    onEnabledChange(checked)

                }, checked = isChecked,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colorGray0,
                    uncheckedThumbColor = colorGray0,
                    checkedTrackColor = mainColor,
                    uncheckedTrackColor = colorGray10,
                    checkedBorderColor = colorGray10,
                    checkedIconColor = colorGray10,
                    uncheckedBorderColor = colorGray10,
                    uncheckedIconColor = colorGray10,
                    disabledCheckedThumbColor = colorGray10,
                    disabledCheckedTrackColor = colorGray10,
                    disabledCheckedBorderColor = Color.Unspecified,
                    disabledCheckedIconColor = Color.Unspecified,
                    disabledUncheckedThumbColor = colorGray10,
                    disabledUncheckedTrackColor = colorGray10,
                    disabledUncheckedBorderColor = Color.Unspecified,
                    disabledUncheckedIconColor = Color.Unspecified,
                )
            )

        }

        if (isChecked) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth()) {

                TextButton(
                    onClick = {
                        onPresetTimeClick("오전 09:00")

                    },
                    shape = RoundedCornerShape(30.dp),
                    border = if(selectedIndex == 0) null else BorderStroke(width = 1.dp, color = colorGray30),
                    colors = ButtonColors(
                        contentColor = if (selectedIndex == 0) Color.Black else Color.White,
                        containerColor = if (selectedIndex == 0) Color.Black else Color.White,
                        disabledContentColor = if (selectedIndex == 0) Color.Black else Color.White,
                        disabledContainerColor = if (selectedIndex == 0) Color.Black else Color.White
                    ),
//                    modifier = if (selectedIndex == 0) timeSelectedButtonModifier else timeDefaultButtonModifier
                ) {
                    Text(
                        "오전 9시", color = if (selectedIndex == 0) Color.White else colorGray80,
                        fontFamily = fontFamily(), fontWeight = FontWeight.Normal, fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = {
                        onPresetTimeClick("오후 12:00")
                    },
                    shape = RoundedCornerShape(30.dp),
                    border = if(selectedIndex == 1) null else BorderStroke(width = 1.dp, color = colorGray30),
                    colors = ButtonColors(
                        contentColor = if (selectedIndex == 1) Color.Black else Color.White,
                        containerColor = if (selectedIndex == 1) Color.Black else Color.White,
                        disabledContentColor = if (selectedIndex == 1) Color.Black else Color.White,
                        disabledContainerColor = if (selectedIndex == 1) Color.Black else Color.White
                    ),
//                    modifier = if (selectedIndex == 1) timeSelectedButtonModifier else timeDefaultButtonModifier
                ) {
                    Text(
                        "오후 12시", color = if (selectedIndex == 1) Color.White else colorGray80,
                        fontFamily = fontFamily(), fontWeight = FontWeight.Normal, fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = {
                        onPresetTimeClick("오후 09:00")

                    },
                    shape = RoundedCornerShape(30.dp),
                    border = if(selectedIndex == 2) null else BorderStroke(width = 1.dp, color = colorGray30),
                    colors = ButtonColors(
                        contentColor = if (selectedIndex == 2) Color.Black else Color.White,
                        containerColor = if (selectedIndex == 2) Color.Black else Color.White,
                        disabledContentColor = if (selectedIndex == 2) Color.Black else Color.White,
                        disabledContainerColor = if (selectedIndex == 2) Color.Black else Color.White
                    ),
//                    modifier = if (selectedIndex == 2) timeSelectedButtonModifier else timeDefaultButtonModifier
                ) {
                    Text(
                        "오후 9시", color = if (selectedIndex == 2) Color.White else colorGray80,
                        fontFamily = fontFamily(), fontWeight = FontWeight.Normal, fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                TextButton(
                    onClick = {
                        // 저장했을 때만 선택 상태가 바뀐다.
                        onCustomTimeClick(type)
                    },
                    shape = RoundedCornerShape(30.dp),
                    border = if(selectedIndex == 3) null else BorderStroke(width = 1.dp, color = colorGray30),
                    colors = ButtonColors(
                        contentColor = if (selectedIndex == 3) Color.Black else Color.White,
                        containerColor = if (selectedIndex == 3) Color.Black else Color.White,
                        disabledContentColor = if (selectedIndex == 3) Color.Black else Color.White,
                        disabledContainerColor = if (selectedIndex == 3) Color.Black else Color.White
                    ),
//                    modifier = if (selectedIndex == 3) timeSelectedButtonModifier else timeDefaultButtonModifier
                ) {
                    Text(
                        "직접 설정", color = if (selectedIndex == 3) Color.White else colorGray80,
                        fontFamily = fontFamily(), fontWeight = FontWeight.Normal, fontSize = 12.sp,
                    )
                }
            }
        }

    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PushNotificationTimeBottomSheet(
    type: String,
    openBottomSheet: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {

    val sheetState = rememberModalBottomSheetState()

    var customTimeAmPm by remember { mutableStateOf("오전") }
    var customTimeHour by remember { mutableStateOf("09") }
    var customTimeMin by remember { mutableStateOf("00") }

    // 시트를 열 때마다 피커 초기값(오전 09:00)과 저장 값이 일치하도록 초기화한다.
    LaunchedEffect(openBottomSheet) {
        if (openBottomSheet) {
            customTimeAmPm = "오전"
            customTimeHour = "09"
            customTimeMin = "00"
        }
    }


    if (openBottomSheet) ModalBottomSheet(
        onDismissRequest = {
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(28.dp),
        containerColor = mainBackgroundColor,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 24.dp)
    ) {

        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp)) {

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "푸시알림 시간 설정",
                    textAlign = TextAlign.Center,
                    fontFamily = fontFamily(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorGray100
                )

                TextButton(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    onClick = {


                        val text = "$customTimeAmPm $customTimeHour:$customTimeMin"
                        onSave(type, NotificationTimeFormat.normalize(text) ?: text)
                        onDismiss()

                    }) {
                    Text(
                        text = "저장",
                        textAlign = TextAlign.Center,
                        fontFamily = fontFamily(),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorGray100
                    )

                }
            }

            CustomTimePicker(initialHour = 9, initialMinute = 0) { hour, minute, isAm ->

                if (isAm) customTimeAmPm = "오전" else customTimeAmPm = "오후"

                customTimeHour = hour.toString().padStart(2, '0')
                customTimeMin = if (minute == 0) "00"
                else if (minute < 10) "0$minute"
                else minute.toString()

            }
        }
    }
}

@OptIn(ExperimentalTime::class)
fun setNotification(alarmService: AlarmeeService, type: String, time: String) {

    val localService = alarmService.local
    val uuid = if(type == "Todo") "TodoNoti" else "PlanNoti"

    val parsed = NotificationTimeFormat.parse(time) ?: return

    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    localService.cancel(uuid = uuid)

    localService.schedule(
        alarmee = Alarmee(
            uuid = uuid,
            notificationTitle = if(type == "Todo") "오늘의 할일을 알려드려요" else "오늘의 일정을 알려드려요",
            notificationBody = "",
            scheduledDateTime = LocalDateTime(year = now.year, month = now.month, day = now.day, hour = parsed.hour, minute = parsed.minute),
//            repeatInterval = RepeatInterval.Custom(duration = 1.days),
            repeatInterval = RepeatInterval.Daily,
            androidNotificationConfiguration = AndroidNotificationConfiguration( // Required configuration for Android target only (this parameter is ignored on iOS)
                priority = AndroidNotificationPriority.HIGH,
                channelId = "$type ChannelId",
            ),
            iosNotificationConfiguration = IosNotificationConfiguration(),
        )
    )

}
