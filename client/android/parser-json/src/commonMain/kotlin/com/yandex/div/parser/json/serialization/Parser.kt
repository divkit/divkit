package com.yandex.div.parser.json.serialization

internal interface Parser<D, V> : Serializer<D, V>, Deserializer<D, V>
