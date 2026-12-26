package com.vgodsecurity.ui.llm

sealed class LLMEvent {
    object Idle : LLMEvent()
    data class Ongoing(val token: String) : LLMEvent()
    object Complete : LLMEvent()
    data class Error(val message: String) : LLMEvent()
    data class Progress(val percent: Float, val message: String) : LLMEvent()
    data class ModelLoaded(val path: String) : LLMEvent()
}
