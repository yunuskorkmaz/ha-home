package dev.yunuskorkmaz.evtile.shared.ha

// Son başarılı adresin saklandığı yer. Saatte TileService istekler arası
// yaşamadığı için DataStore'lu bir uygulaması verilir; bellekteki sürüm
// telefon ve testler içindir.
interface AddressPreference {
    suspend fun get(): AddressKind?
    suspend fun set(kind: AddressKind)
}

class InMemoryAddressPreference(initial: AddressKind? = null) : AddressPreference {
    @Volatile
    private var value: AddressKind? = initial

    override suspend fun get(): AddressKind? = value

    override suspend fun set(kind: AddressKind) {
        value = kind
    }
}
