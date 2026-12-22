package com.example.habittracker.ui.settings

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import com.example.habittracker.HabitTrackerApp
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.data.room.RoomHabitTrackerRepository
import com.example.habittracker.data.room.RoomRepositoryProvider
import com.example.habittracker.databinding.FragmentSettingsBinding
import com.example.habittracker.work.HydrationReminderScheduler
import com.example.habittracker.work.HydrationWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefsMirror: PrefsStorage
    private var repository: RoomHabitTrackerRepository? = null

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { updateNotificationStatus() }

    private val createBackupDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri ?: return@registerForActivityResult
        val appContext = context?.applicationContext ?: return@registerForActivityResult
        lifecycleScope.launch {
            runCatching {
                val repo = RoomRepositoryProvider.get(appContext)
                repository = repo
                val json = repo.createBackupJson()
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Unable to open backup destination")
                }
            }.onSuccess {
                Toast.makeText(appContext, appContext.getString(com.example.habittracker.R.string.backup_export_success), Toast.LENGTH_LONG).show()
            }.onFailure {
                Toast.makeText(appContext, appContext.getString(com.example.habittracker.R.string.backup_operation_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    private val openBackupDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        val appContext = context?.applicationContext ?: return@registerForActivityResult
        lifecycleScope.launch {
            val result = runCatching {
                val json = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read backup file")
                }
                val repo = RoomRepositoryProvider.get(appContext)
                repository = repo
                val restored = repo.restoreBackupJson(json)
                if (restored) {
                    val theme = repo.getThemeMode()
                    val interval = repo.getHydrationIntervalMinutes()
                    // Keep only startup-critical preferences mirrored while Room remains authoritative.
                    PrefsStorage(appContext).apply {
                        setThemeMode(theme)
                        setHydrationIntervalMinutes(interval)
                    }
                    theme to interval
                } else null
            }
            result.onSuccess { restoredSettings ->
                val message = if (restoredSettings != null) {
                    com.example.habittracker.R.string.backup_import_success
                } else {
                    com.example.habittracker.R.string.backup_invalid_file
                }
                Toast.makeText(appContext, appContext.getString(message), Toast.LENGTH_LONG).show()
                restoredSettings?.let { (theme, interval) ->
                    applyTheme(theme)
                    HydrationReminderScheduler(appContext).updateSchedule(interval)
                    activity?.recreate()
                }
            }.onFailure {
                Toast.makeText(appContext, appContext.getString(com.example.habittracker.R.string.backup_operation_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefsMirror = PrefsStorage(requireContext())
        setupAppearanceSettings()
        setupHydrationSettings()
        setupNotificationSettings()
        setupBackupSettings()
        loadSettings()
    }

    private suspend fun getRepository(): RoomHabitTrackerRepository {
        return repository ?: RoomRepositoryProvider.get(requireContext()).also { repository = it }
    }

    private fun loadSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { RoomRepositoryProvider.get(requireContext()) }
                .onSuccess { repo ->
                    repository = repo
                    val theme = repo.getThemeMode()
                    val interval = repo.getHydrationIntervalMinutes()
                    if (_binding != null) {
                        when (theme) {
                            PrefsStorage.THEME_LIGHT -> binding.radioThemeLight.isChecked = true
                            PrefsStorage.THEME_DARK -> binding.radioThemeDark.isChecked = true
                            else -> binding.radioThemeSystem.isChecked = true
                        }
                        binding.numberPicker.minValue = PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES
                        binding.numberPicker.maxValue = PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
                        binding.numberPicker.value = interval
                        binding.numberPicker.wrapSelectorWheel = false
                        binding.textReminderSchedule.text = getString(
                            com.example.habittracker.R.string.reminder_schedule_interval, interval
                        )
                    }
                    // Synchronize the bootstrap mirror after Room initialization/migration.
                    prefsMirror.setThemeMode(theme)
                    prefsMirror.setHydrationIntervalMinutes(interval)
                }
                .onFailure {
                    context?.let {
                        Toast.makeText(it, getString(com.example.habittracker.R.string.backup_operation_failed), Toast.LENGTH_LONG).show()
                    }
                }
        }
    }

    private fun setupAppearanceSettings() {
        binding.radioGroupTheme.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                binding.radioThemeLight.id -> PrefsStorage.THEME_LIGHT
                binding.radioThemeDark.id -> PrefsStorage.THEME_DARK
                else -> PrefsStorage.THEME_SYSTEM
            }
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching { getRepository().setThemeMode(mode) }
                    .onSuccess {
                        prefsMirror.setThemeMode(mode)
                        applyTheme(mode)
                    }
                    .onFailure { showSettingsError() }
            }
        }
    }

    private fun applyTheme(mode: String) {
        val delegateMode = when (mode) {
            PrefsStorage.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            PrefsStorage.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(delegateMode)
    }

    private fun setupHydrationSettings() {
        binding.numberPicker.minValue = PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES
        binding.numberPicker.maxValue = PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
        binding.numberPicker.wrapSelectorWheel = false
        binding.buttonSaveInterval.setOnClickListener {
            val minutes = binding.numberPicker.value
            viewLifecycleOwner.lifecycleScope.launch {
                runCatching { getRepository().setHydrationIntervalMinutes(minutes) }
                    .onSuccess {
                        prefsMirror.setHydrationIntervalMinutes(minutes)
                        scheduleHydrationWorker(minutes)
                        binding.textReminderSchedule.text = getString(
                            com.example.habittracker.R.string.reminder_schedule_interval, minutes
                        )
                        Toast.makeText(
                            requireContext(),
                            getString(com.example.habittracker.R.string.reminder_interval_saved, minutes),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .onFailure { showSettingsError() }
            }
        }
    }

    private fun setupNotificationSettings() {
        binding.buttonNotificationSettings.setOnClickListener {
            val context = requireContext()
            val permissionMissing = Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (permissionMissing) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                })
            }
        }
        WorkManager.getInstance(requireContext())
            .getWorkInfosForUniqueWorkLiveData(HydrationWorker.WORK_NAME)
            .observe(viewLifecycleOwner) { workInfos ->
                val scheduled = workInfos.any {
                    it.state == androidx.work.WorkInfo.State.ENQUEUED ||
                        it.state == androidx.work.WorkInfo.State.RUNNING
                }
                binding.textReminderSchedule.text = getString(
                    if (scheduled) com.example.habittracker.R.string.reminder_schedule_active
                    else com.example.habittracker.R.string.reminder_schedule_pending
                )
            }
        updateNotificationStatus()
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) updateNotificationStatus()
    }

    private fun updateNotificationStatus() {
        val context = context ?: return
        val appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channelEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.getNotificationChannel(HabitTrackerApp.HYDRATION_CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
        } else true
        val enabled = appNotificationsEnabled && channelEnabled
        binding.textNotificationStatus.text = getString(
            if (enabled) com.example.habittracker.R.string.notifications_enabled
            else com.example.habittracker.R.string.notifications_disabled
        )
        binding.buttonNotificationSettings.text = getString(
            if (enabled) com.example.habittracker.R.string.action_notification_settings
            else com.example.habittracker.R.string.action_enable_notifications
        )
    }

    private fun setupBackupSettings() {
        binding.buttonExportBackup.setOnClickListener {
            createBackupDocument.launch("HabitTracker-backup.json")
        }
        binding.buttonImportBackup.setOnClickListener {
            openBackupDocument.launch(arrayOf("application/json", "text/json", "text/plain"))
        }
    }

    private fun scheduleHydrationWorker(minutes: Int) {
        HydrationReminderScheduler(requireContext()).updateSchedule(minutes)
    }

    private fun showSettingsError() {
        val currentContext = context ?: return
        Toast.makeText(
            currentContext,
            currentContext.getString(com.example.habittracker.R.string.backup_operation_failed),
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
