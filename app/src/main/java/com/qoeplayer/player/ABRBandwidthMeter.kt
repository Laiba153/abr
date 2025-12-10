/**
 * QoE ABR Evaluator - Custom Bandwidth Meter
 * 
 * This component provides bandwidth measurements to ExoPlayer and our ABR algorithms.
 * It can operate in normal mode (measuring real network) or simulation mode
 * (using synthetic throughput traces for controlled testing).
 */

package com.qoeplayer.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.qoeplayer.models.SegmentInfo
import com.qoeplayer.network.NetworkSimulator

/**
 * Custom Bandwidth Meter with simulation support
 */
@UnstableApi
class ABRBandwidthMeter(
    context: Context,
    private val networkSimulator: NetworkSimulator? = null
) : BandwidthMeter {
    
    private val defaultMeter: DefaultBandwidthMeter = DefaultBandwidthMeter.Builder(context)
        .build()
    
    private val mainHandler = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<BandwidthMeter.EventListener>()
    
    private var useSimulation = false
    private var lastMeasuredBitrateEstimate = 0L
    private var currentSegmentStart = 0L
    private var currentSegmentBytes = 0L
    
    private var onThroughputMeasured: ((Long, SegmentInfo?) -> Unit)? = null
    
    /**
     * Enable or disable simulation mode
     */
    fun setSimulationMode(enabled: Boolean) {
        useSimulation = enabled && networkSimulator != null
    }
    
    /**
     * Set callback for throughput measurements
     */
    fun setOnThroughputMeasuredListener(listener: (Long, SegmentInfo?) -> Unit) {
        onThroughputMeasured = listener
    }
    
    override fun getBitrateEstimate(): Long {
        return if (useSimulation && networkSimulator != null) {
            networkSimulator.getCurrentThroughputBps()
        } else {
            defaultMeter.bitrateEstimate
        }
    }
    
    override fun getTransferListener(): TransferListener {
        return object : TransferListener {
            override fun onTransferInitializing(
                source: DataSource,
                dataSpec: androidx.media3.datasource.DataSpec,
                isNetwork: Boolean
            ) {
                currentSegmentStart = System.currentTimeMillis()
                currentSegmentBytes = 0L
                defaultMeter.transferListener.onTransferInitializing(source, dataSpec, isNetwork)
            }
            
            override fun onTransferStart(
                source: DataSource,
                dataSpec: androidx.media3.datasource.DataSpec,
                isNetwork: Boolean
            ) {
                defaultMeter.transferListener.onTransferStart(source, dataSpec, isNetwork)
            }
            
            override fun onBytesTransferred(
                source: DataSource,
                dataSpec: androidx.media3.datasource.DataSpec,
                isNetwork: Boolean,
                bytesTransferred: Int
            ) {
                currentSegmentBytes += bytesTransferred
                defaultMeter.transferListener.onBytesTransferred(source, dataSpec, isNetwork, bytesTransferred)
            }
            
            override fun onTransferEnd(
                source: DataSource,
                dataSpec: androidx.media3.datasource.DataSpec,
                isNetwork: Boolean
            ) {
                val transferDuration = System.currentTimeMillis() - currentSegmentStart
                if (transferDuration > 0 && currentSegmentBytes > 0) {
                    lastMeasuredBitrateEstimate = (currentSegmentBytes * 8 * 1000) / transferDuration
                    
                    val segmentInfo = SegmentInfo(
                        index = 0,
                        durationMs = 4000,
                        sizeBytes = currentSegmentBytes,
                        bitrate = lastMeasuredBitrateEstimate,
                        downloadTimeMs = transferDuration
                    )
                    
                    onThroughputMeasured?.invoke(lastMeasuredBitrateEstimate, segmentInfo)
                    
                    notifyListeners()
                }
                
                defaultMeter.transferListener.onTransferEnd(source, dataSpec, isNetwork)
            }
        }
    }
    
    override fun addEventListener(
        eventHandler: Handler,
        eventListener: BandwidthMeter.EventListener
    ) {
        listeners.add(eventListener)
        defaultMeter.addEventListener(eventHandler, eventListener)
    }
    
    override fun removeEventListener(eventListener: BandwidthMeter.EventListener) {
        listeners.remove(eventListener)
        defaultMeter.removeEventListener(eventListener)
    }
    
    private fun notifyListeners() {
        val estimate = bitrateEstimate
        mainHandler.post {
            listeners.forEach { listener ->
                listener.onBandwidthSample(0, 0, estimate)
            }
        }
    }
    
    /**
     * Get the last measured throughput
     */
    fun getLastMeasuredThroughput(): Long = lastMeasuredBitrateEstimate
    
    /**
     * Reset measurements
     */
    fun reset() {
        lastMeasuredBitrateEstimate = 0L
        currentSegmentBytes = 0L
    }
}
