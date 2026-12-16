package photopher.core.appearance

/** The user's three appearance choices. */
data class Appearance(val highContrast: Boolean, val largerText: Boolean, val fewerAnimations: Boolean) {
    companion object {
        /** Everything off. */
        val DEFAULT = Appearance(highContrast = false, largerText = false, fewerAnimations = false)
    }
}
