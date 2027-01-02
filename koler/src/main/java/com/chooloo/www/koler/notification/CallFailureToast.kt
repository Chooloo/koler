package com.chooloo.www.koler.notification

import android.content.Context
import android.widget.Toast
import com.chooloo.www.chooloolib.di.ApplicationScope
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.repository.CallRepository
import com.chooloo.www.koler.ui.common.CallLabels
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@Singleton
class CallFailureToast @Inject constructor(
    @ApplicationContext private val context: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val callRepository: CallRepository,
) {
    private var job: Job? = null

    fun attach() {
        job?.cancel()
        job = applicationScope.launch(Dispatchers.Main) {
            callRepository.failure.filterNotNull().collect(::showWithoutCallScreen)
        }
    }

    private fun showWithoutCallScreen(failure: CallFailure) {
        if (callRepository.isCallScreenShown.value) return
        if (callRepository.isCallScreenOpening.value) return
        Toast.makeText(context, CallLabels.text(failure, context), Toast.LENGTH_SHORT).show()
        callRepository.clearFailure()
    }
}
