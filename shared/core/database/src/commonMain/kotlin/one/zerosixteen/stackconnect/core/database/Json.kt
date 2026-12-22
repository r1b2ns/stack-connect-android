package one.zerosixteen.stackconnect.core.database

import one.zerosixteen.stackconnect.core.model.StackJson

internal inline fun <reified T> toJson(value: T): String = StackJson.encodeToString(value)

internal inline fun <reified T> fromJson(json: String): T = StackJson.decodeFromString(json)
