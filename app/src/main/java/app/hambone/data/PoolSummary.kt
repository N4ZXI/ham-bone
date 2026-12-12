package app.hambone.data

/** One pool as installed on the device, with its validity window. */
data class PoolSummary(
    val ref: PoolRef,
    val pool: Pool?,
    val expiry: Expiry,
) {
    val installed: Boolean get() = pool != null
}
