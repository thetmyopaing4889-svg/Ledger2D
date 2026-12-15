package com.myanmar.cherry.knowledgeprobe

import java.io.File

internal fun localReviewAsset(name:String):File {
    val original=File("src/main/assets/d2a-curated",name)
    return if(original.isFile) original else File("build/generated/cherryKnowledgeAssets/d2a-curated",name)
}
