package io.wid.dearby.entities.activity

import io.wid.dearby.shared.lib.PlaceMapTarget

/** 지도에 그릴 장소. 좌표가 없으면(글자 주소만 적은 장소) null이라 지도 없이 주소 글만 보인다 */
fun ActivityPlace.mapTarget(): PlaceMapTarget? = PlaceMapTarget.of(
    name =
    ActivityLabels.nonEmpty(name) ?: ActivityLabels.nonEmpty(address)
        ?: ActivityLabels.nonEmpty(short),
    latitude = lat,
    longitude = lng,
)
