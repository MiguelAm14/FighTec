package com.example.fightec.entities

/** Where the last fight result is on its way to the server (and-002, COUNT-07). */
/** SAVED_OFFLINE: kept on the phone, to be sent later (and-004, ROOM-05). */
enum class SubmissionState { IDLE, SENDING, SAVED, SAVED_OFFLINE, FAILED }
