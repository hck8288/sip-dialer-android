/*
 * Copyright (c) 2010-2023 Belledonne Communications SARL.
 *
 * This file is part of linphone-android (see https://www.linphone.org).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.linphone.ui.main.dialer

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import org.linphone.LinphoneApplication.Companion.coreContext
import org.linphone.R
import org.linphone.core.CallLog
import org.linphone.core.tools.Log
import org.linphone.databinding.FragmentDialerBinding
import org.linphone.ui.GenericFragment
import org.linphone.utils.LinphoneUtils
import org.linphone.utils.TimestampUtils

class DialerFragment : GenericFragment() {
    companion object {
        private const val TAG = "[Dialer Fragment]"
        private const val MAX_RECENTS = 4
    }

    private lateinit var binding: FragmentDialerBinding
    private var number = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentDialerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        buildKeypad()

        binding.backspace.setOnClickListener {
            if (number.isNotEmpty()) {
                number = number.dropLast(1)
                updateNumber()
            }
        }

        binding.callButton.setOnClickListener { dial() }

        binding.collapseKeyboard.setOnClickListener { setKeypadVisible(false) }
        binding.expandKeyboard.setOnClickListener { setKeypadVisible(true) }
        binding.recentsAll.setOnClickListener {
            findNavController().navigate(R.id.action_global_historyListFragment)
        }

        binding.navContacts.setOnClickListener {
            findNavController().navigate(R.id.action_global_contactsListFragment)
        }
        binding.navMessages.setOnClickListener {
            findNavController().navigate(R.id.action_global_conversationsListFragment)
        }
        binding.navSettings.setOnClickListener {
            findNavController().navigate(R.id.action_global_settingsFragment)
        }

        updateNumber()
        refreshRecents()
    }

    override fun onResume() {
        super.onResume()
        refreshRecents()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun buildKeypad() {
        val keys = listOf(
            "1" to "", "2" to "ABC", "3" to "DEF",
            "4" to "GHI", "5" to "JKL", "6" to "MNO",
            "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
            "*" to "+", "0" to "⌴", "#" to ""
        )

        binding.keypad.removeAllViews()
        val size = dp(76)
        val margin = dp(4)

        for ((digit, letters) in keys) {
            val container = FrameLayout(requireContext())
            container.background = ContextCompat.getDrawable(requireContext(), R.drawable.dialer_key_bg)
            container.isClickable = true
            container.isFocusable = true

            val digitView = TextView(requireContext()).apply {
                text = digit
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_main2_900))
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            }
            container.addView(digitView, FrameLayout.LayoutParams(-1, -1))

            if (letters.isNotEmpty()) {
                val lettersView = TextView(requireContext()).apply {
                    text = letters
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                    setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_main2_500))
                    setPadding(0, 0, 0, dp(12))
                }
                container.addView(lettersView, FrameLayout.LayoutParams(-1, -1))
            }

            container.setOnClickListener { appendDigit(digit) }
            if (digit == "0") {
                container.setOnLongClickListener {
                    appendDigit("+")
                    true
                }
            }

            val params = GridLayout.LayoutParams()
            params.width = size
            params.height = size
            params.setMargins(margin, margin, margin, margin)
            binding.keypad.addView(container, params)
        }
    }

    private fun appendDigit(digit: String) {
        if (number.length >= 32) return
        number += digit
        updateNumber()
    }

    @SuppressLint("SetTextI18n")
    private fun updateNumber() {
        binding.dialerNumber.text = number
        binding.backspace.visibility = if (number.isEmpty()) View.GONE else View.VISIBLE
        binding.callButton.isEnabled = number.isNotEmpty()
        binding.callButton.alpha = if (number.isEmpty()) 0.35f else 1f
    }

    private fun dial() {
        val target = number.trim()
        if (target.isEmpty()) return

        coreContext.postOnCoreThread { core ->
            val address = core.interpretUrl(target, LinphoneUtils.applyInternationalPrefix())
            if (address != null) {
                Log.i("$TAG Calling [$target]")
                coreContext.startAudioCall(address)
            } else {
                Log.e("$TAG Failed to parse [$target] as SIP address")
            }
        }
    }

    private fun setKeypadVisible(visible: Boolean) {
        binding.keypad.visibility = if (visible) View.VISIBLE else View.GONE
        binding.collapseKeyboard.visibility = if (visible) View.VISIBLE else View.GONE
        binding.expandKeyboard.visibility = if (visible) View.GONE else View.VISIBLE
    }

    private fun refreshRecents() {
        coreContext.postOnCoreThread { core ->
            val logs = try {
                core.callLogs
            } catch (e: Exception) {
                Log.e("$TAG Failed to fetch call logs: $e")
                emptyArray<CallLog>()
            }

            val rows = logs.take(MAX_RECENTS).map { log ->
                val address = log.remoteAddress
                val name = LinphoneUtils.getDisplayName(address)
                val value = address?.username ?: ""
                val time = TimestampUtils.timeToString(log.startDate)
                SimpleRecent(name, value, time)
            }

            activity?.runOnUiThread {
                if (isAdded) renderRecents(rows)
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun renderRecents(rows: List<SimpleRecent>) {
        binding.recentsContainer.removeAllViews()

        if (rows.isEmpty()) {
            val empty = TextView(requireContext()).apply {
                text = getString(R.string.dialer_no_recents)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_main2_500))
                gravity = Gravity.CENTER
            }
            binding.recentsContainer.addView(empty, LinearLayout.LayoutParams(-1, dp(48)))
            return
        }

        for (row in rows) {
            val rowView = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, dp(7))
                isClickable = true
            }

            val text = TextView(requireContext()).apply {
                text = row.name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_main2_900))
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            rowView.addView(text, LinearLayout.LayoutParams(0, -2, 1f))

            val timeView = TextView(requireContext()).apply {
                setText(row.time)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.gray_main2_500))
            }
            rowView.addView(timeView)

            rowView.setOnClickListener {
                number = row.number
                updateNumber()
            }

            binding.recentsContainer.addView(rowView)

            val divider = View(requireContext()).apply {
                setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.gray_200))
            }
            binding.recentsContainer.addView(divider, LinearLayout.LayoutParams(-1, 1))
        }
    }

    private data class SimpleRecent(val name: String, val number: String, val time: String)
}
