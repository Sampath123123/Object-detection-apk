package com.google.mlkit.md.productsearch

import android.content.Context
import com.google.mlkit.md.objectdetection.SearchableObjectInfo

/**
 * Local result mapper for the detector app.
 *
 * The original sample expected a product-search backend and filled the UI with fake placeholder
 * products. Here we map detections directly to a single local result so the UI shows the actual
 * object label and confidence from the model.
 */
class SearchEngine(context: Context) {

    fun search(
        detectedObject: SearchableObjectInfo,
        listener: (detectedObject: SearchableObjectInfo, productList: List<Product>) -> Unit
    ) {
        listener.invoke(
            detectedObject,
            listOf(
                Product(
                    imageUrl = "",
                    title = detectedObject.displayTitle,
                    subtitle = detectedObject.displaySubtitle
                )
            )
        )
    }

    fun shutdown() = Unit
}
