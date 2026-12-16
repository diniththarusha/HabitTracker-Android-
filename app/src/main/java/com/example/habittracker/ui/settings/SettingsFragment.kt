package com.example.habittracker.ui.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.habittracker.data.PrefsStorage
import com.example.habittracker.databinding.FragmentSettingsBinding
import com.example.habittracker.work.HydrationWorker
import java.util.concurrent.TimeUnit

class SettingsFragment : Fragment() {
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: PrefsStorage

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        storage = PrefsStorage(requireContext())

        setupAppearanceSettings()
        setupHydrationSettings()
    }

    private fun setupAppearanceSettings() {
        when (storage.getThemeMode()) {
            PrefsStorage.THEME_LIGHT -> binding.radioThemeLight.isChecked = true
            PrefsStorage.THEME_DARK -> binding.radioThemeDark.isChecked = true
            else -> binding.radioThemeSystem.isChecked = true
        }

        binding.radioGroupTheme.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                binding.radioThemeLight.id -> PrefsStorage.THEME_LIGHT
                binding.radioThemeDark.id -> PrefsStorage.THEME_DARK
                else -> PrefsStorage.THEME_SYSTEM
            }
            storage.setThemeMode(mode)
            val delegateMode = when (mode) {
                PrefsStorage.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                PrefsStorage.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(delegateMode)
        }
    }

    private fun setupHydrationSettings() {
        val current = storage.getHydrationIntervalMinutes()
        binding.numberPicker.minValue = PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES
        binding.numberPicker.maxValue = PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
        binding.numberPicker.value = current
        binding.numberPicker.wrapSelectorWheel = false

        binding.buttonSaveInterval.setOnClickListener {
            val minutes = binding.numberPicker.value
            storage.setHydrationIntervalMinutes(minutes)
            scheduleHydrationWorker(minutes)
        }
    }

    private fun scheduleHydrationWorker(minutes: Int) {
        val safeMinutes = minutes.coerceIn(
            PrefsStorage.MIN_HYDRATION_INTERVAL_MINUTES,
            PrefsStorage.MAX_HYDRATION_INTERVAL_MINUTES
        )
        val request = PeriodicWorkRequestBuilder<HydrationWorker>(
            safeMinutes.toLong(), TimeUnit.MINUTES
        ).build()
        WorkManager.getInstance(requireContext()).enqueueUniquePeriodicWork(
            HydrationWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
