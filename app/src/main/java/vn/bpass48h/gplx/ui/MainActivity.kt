package vn.bpass48h.gplx.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.databinding.ActivityMainBinding
import vn.bpass48h.gplx.model.FrameworkRefs
import vn.bpass48h.gplx.ui.exams.ExamsFragment
import vn.bpass48h.gplx.ui.framework.FrameworkFragment
import vn.bpass48h.gplx.ui.practice.PracticeFragment
import vn.bpass48h.gplx.ui.signs.SignsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeTag: String = TAG_FRAMEWORK

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            showTab(R.id.nav_framework)
        } else {
            activeTag = savedInstanceState.getString(STATE_ACTIVE_TAG, TAG_FRAMEWORK)
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }

        handleDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACTIVE_TAG, activeTag)
    }

    private fun handleDeepLink(intent: Intent?) {
        val ref = intent?.getStringExtra(EXTRA_OPEN_FRAMEWORK_REF)
        if (!ref.isNullOrBlank()) {
            intent.removeExtra(EXTRA_OPEN_FRAMEWORK_REF)
            openFrameworkRef(ref)
            return
        }
        val tab = intent?.getIntExtra(EXTRA_OPEN_TAB, -1) ?: -1
        if (tab in 0..3) {
            intent?.removeExtra(EXTRA_OPEN_TAB)
            switchToTabIndex(tab)
        }
    }

    fun switchToTabIndex(index: Int) {
        val itemId = when (index) {
            0 -> R.id.nav_framework
            1 -> R.id.nav_signs
            2 -> R.id.nav_exams
            3 -> R.id.nav_practice
            else -> R.id.nav_framework
        }
        binding.bottomNav.selectedItemId = itemId
    }

    fun openFrameworkRef(ref: String) {
        val targetTab = FrameworkRefs.tabIndexFor(ref)
        switchToTabIndex(targetTab)
        binding.root.post {
            if (targetTab == 0) {
                (supportFragmentManager.findFragmentByTag(TAG_FRAMEWORK) as? FrameworkFragment)
                    ?.focusCard(ref)
            } else {
                (supportFragmentManager.findFragmentByTag(TAG_SIGNS) as? SignsFragment)
                    ?.focusSection(ref)
            }
        }
    }

    private fun showTab(itemId: Int) {
        val (tag, factory) = when (itemId) {
            R.id.nav_framework -> TAG_FRAMEWORK to { FrameworkFragment() }
            R.id.nav_signs -> TAG_SIGNS to { SignsFragment() }
            R.id.nav_exams -> TAG_EXAMS to { ExamsFragment() }
            R.id.nav_practice -> TAG_PRACTICE to { PracticeFragment() }
            else -> TAG_FRAMEWORK to { FrameworkFragment() }
        }
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()
        fm.fragments.forEach { if (it.isVisible) tx.hide(it) }
        var target: Fragment? = fm.findFragmentByTag(tag)
        if (target == null) {
            target = factory()
            tx.add(R.id.fragmentContainer, target, tag)
        } else {
            tx.show(target)
        }
        tx.commitAllowingStateLoss()
        activeTag = tag
    }

    companion object {
        const val EXTRA_OPEN_FRAMEWORK_REF = "extra_open_framework_ref"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        private const val STATE_ACTIVE_TAG = "state_active_tag"
        private const val TAG_FRAMEWORK = "tab_framework"
        private const val TAG_SIGNS = "tab_signs"
        private const val TAG_EXAMS = "tab_exams"
        private const val TAG_PRACTICE = "tab_practice"
    }
}
