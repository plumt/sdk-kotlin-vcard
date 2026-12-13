package net.plumt.vcard

/** 테스트가 같이 쓰는 코덱 인스턴스. 상태가 없어 하나로 충분하다. */
internal val codec: VCardCodec = VCardCodec.create()
