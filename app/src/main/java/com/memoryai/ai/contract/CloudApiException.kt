package com.memoryai.ai.contract

class CloudApiException(val httpCode: Int, message: String) : Exception(message)
