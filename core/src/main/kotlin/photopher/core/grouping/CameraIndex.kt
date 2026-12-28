package photopher.core.grouping

import photopher.core.photo.PhotoId

/**
 * One snapshot's photos by the camera make and model recorded in them, worked out once from [photosInOrder] (every
 * photo in the fixed photo order). A group is one exact name: names that differ only in capitals are two groups, which
 * the name order puts side by side. Immutable after construction.
 */
internal class CameraIndex(photosInOrder: List<OrderedPhoto>, private val nameOrder: Comparator<String>) {
    /** The photos of one make: [all] of them, and split into those of each model and those with no model. */
    private class Make {
        val all = ArrayList<PhotoId>()
        val models = HashMap<String, MutableList<PhotoId>>()
        val withoutModel = ArrayList<PhotoId>()
    }

    private val makes = HashMap<String, Make>()
    private val withoutMake = ArrayList<PhotoId>()

    init {
        for (photo in photosInOrder) {
            val id = photo.summary.id
            val (makeName, modelName) = photo.summary.camera
            // A model alone doesn't say whose it is, so without a make the photo's camera is not known.
            if (makeName == null) {
                withoutMake += id
                continue
            }
            val make = makes.getOrPut(makeName) { Make() }
            make.all += id
            if (modelName == null) make.withoutModel += id else make.models.getOrPut(modelName) { ArrayList() } += id
        }
    }

    /** A tile for each make, then the photos with no make. */
    fun topLevel(): GroupLevel {
        val tiles = inNameOrder(makes.keys).map { name -> tile(GroupKey.CameraMake(name), name, makes.getValue(name).all) }
        return GroupLevel(GroupKey.Top(ShowBy.CAMERA), tiles, withoutMake)
    }

    /** A tile for each model of the make, then its photos with no model; null when no photo has the make. */
    fun makeLevel(key: GroupKey.CameraMake): GroupLevel? {
        val make = makes[key.make] ?: return null
        val tiles = inNameOrder(make.models.keys).map { name ->
            tile(GroupKey.CameraModel(key.make, name), name, make.models.getValue(name))
        }
        return GroupLevel(key, tiles, make.withoutModel, listOf(PathPart(key.make, key)))
    }

    /** The model's photos, or null when it has none. */
    fun modelLevel(key: GroupKey.CameraModel): GroupLevel? {
        val photos = makes[key.make]?.models?.get(key.model) ?: return null
        return GroupLevel(key, emptyList(), photos, listOf(PathPart(key.make, GroupKey.CameraMake(key.make)), PathPart(key.model, key)))
    }

    /** A to Z; names the order finds equal by their exact text, so the order never changes between runs. */
    private fun inNameOrder(names: Collection<String>): List<String> = names.sortedWith(nameOrder.thenComparing(naturalOrder<String>()))

    private fun tile(key: GroupKey, name: String, photos: List<PhotoId>) =
        GroupTile(key, name, photos.size, photos.take(COLLAGE_SIZE), place = null)
}
