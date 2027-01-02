package app.endiq.turtlelauncher.ui.fragment

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import app.endiq.turtlelauncher.context.BrandFont
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper
import app.endiq.turtlelauncher.progresskeeper.TaskCountListener

abstract class BaseFragment : Fragment, TaskCountListener {
    private var mIsTaskRunning: Boolean = false

    constructor() : super()

    constructor(contentLayoutId: Int) : super(contentLayoutId)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        BrandFont.applyTo(requireContext(), view)
    }

    open fun onBackPressed(): Boolean = true

    fun isTaskRunning() = mIsTaskRunning

    fun forceBack() {
        requireActivity().supportFragmentManager.popBackStackImmediate()
    }

    override fun onStart() {
        super.onStart()
        ProgressKeeper.addTaskCountListener(this)
        // Every screen gets the shared list motion (item animator + staggered first
        // population) without each fragment having to remember to wire its own lists.
        view?.let { TurtleTransitions.installMotion(it) }
    }

    override fun onStop() {
        super.onStop()
        ProgressKeeper.removeTaskCountListener(this)
    }

    override fun onUpdateTaskCount(taskCount: Int): Boolean {
        this.mIsTaskRunning = taskCount != 0
        return false
    }
}