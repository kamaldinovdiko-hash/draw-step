package com.drawstep.app.domain

data class NormalizedBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class AiPlannedStep(
    val title: String,
    val instruction: String,
    val detail: String,
    val box: NormalizedBox
)

data class AiPlanResponse(
    val title: String,
    val steps: List<AiPlannedStep>
)

data class DrawingStep(
    val number: Int,
    val title: String,
    val instruction: String,
    val detail: String,
    val imagePath: String
)

data class DrawingTutorial(
    val id: String,
    val title: String,
    val originalImagePath: String,
    val totalSteps: Int,
    val detailLevelLabel: String,
    val createdAt: Long,
    val steps: List<DrawingStep>
)
