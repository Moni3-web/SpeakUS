package com.speakus

data class Option(val say: String, val reply: String)
data class Turn(val bot: String, val options: List<Option>)
data class Topic(
    val id: String,
    val title: String,
    val titleBn: String,
    val emoji: String,
    val keywords: List<String>,
    val turns: List<Turn>,
    val closing: String
)

data class SoundLesson(
    val id: String,
    val symbol: String,
    val title: String,
    val bnCompare: String,
    val howTo: String,
    val mistake: String,
    val words: List<String>,
    val pairs: List<Pair<String, String>>
)
