package com.garam.shared.ui.setting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.garam.shared.auth.AuthRepository
import com.garam.shared.data.Category
import com.garam.shared.data.source.SettingRepository
import com.garam.shared.data.source.TodoRepository
import com.garam.shared.data.source.local.AccountDao
import com.garam.shared.data.source.local.CategoryDao
import com.garam.shared.data.source.local.LocalCategory
import com.garam.shared.data.source.local.LocalUserData
import com.garam.shared.data.source.network.NetworkDataSource
import com.garam.shared.data.toExternal
import com.garam.shared.data.toLocal
import com.garam.shared.data.toNetwork
import com.garam.shared.notification.NotificationType
import com.garam.shared.notification.NotificationTypeState
import com.garam.shared.notification.createAppNotificationController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.forEach
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingViewModel(
    private val authRepository: AuthRepository,
    private val accountDao: AccountDao,
    private val categoryDao : CategoryDao,
    private val todoRepository: TodoRepository,
    private val settingRepository: SettingRepository
) : ViewModel() {

    private val _userInfo = MutableStateFlow<LocalUserData?>(null)
    val userInfo = _userInfo.asStateFlow()

    private val _categories = MutableStateFlow<List<Category>>(emptyList())
    val categories = _categories.asStateFlow()

    init {

        getCurrentUser()

        viewModelScope.launch {
            userInfo.filterNotNull().collectLatest { user ->
                categoryDao.getAllCategory(user.uid).collectLatest { list ->
                    _categories.value = list.toExternal().sortedBy { it.index }
                }
            }
        }
//        getCategory()

    }

    fun getCurrentUser() {

        _userInfo.value = authRepository.currentUser()

//        accountDao.getUserInfo()

    }

    fun upsertCategory(category: Category) = viewModelScope.launch {
        settingRepository.upsertCategory(category, userInfo.value?.uid.toString())
    }

    fun deleteCategory(categoryId: String) = viewModelScope.launch {

        settingRepository.deleteCategory(categoryId, userInfo.value?.uid.toString())
    }

    fun deleteAccount() = viewModelScope.launch {

//        accountDao

        authRepository.deleteAccount()

    }

    fun signOut() = viewModelScope.launch {

        authRepository.signOut()

    }

    private val notificationController by lazy { createAppNotificationController(todoRepository) }

    fun notificationState(type: NotificationType): NotificationTypeState =
        notificationController.state(type)

    /** 시간을 저장하고, 켜진 유형만 다시 예약한다. 잘못된 시간이면 null. */
    fun updateNotificationTime(
        type: NotificationType,
        time: String,
        notificationsAllowed: Boolean,
    ): NotificationTypeState? = notificationController.updateTime(type, time, notificationsAllowed)

    fun setNotificationEnabled(
        type: NotificationType,
        enabled: Boolean,
        notificationsAllowed: Boolean,
    ): NotificationTypeState = notificationController.setEnabled(type, enabled, notificationsAllowed)

    /** 시스템 설정에서 돌아왔을 때 켜진 유형만 예약에 반영한다. */
    fun syncNotifications(notificationsAllowed: Boolean) {
        notificationController.syncEnabled(notificationsAllowed)
    }
}
