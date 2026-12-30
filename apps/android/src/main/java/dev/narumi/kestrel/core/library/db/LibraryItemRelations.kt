package dev.narumi.kestrel.core.library.db

import androidx.room.Embedded
import androidx.room.Relation

data class LibrarySummaryRecord(
    @Embedded val item: LibraryItemEntity,
    val pointCount: Int,
    @Relation(parentColumn = "place_id", entityColumn = "id")
    val place: PlaceEntity?,
    @Relation(parentColumn = "route_id", entityColumn = "id")
    val route: RouteEntity?,
)

data class RoutePoint(
    val revisionId: String,
    val sequence: Int,
    val lat: Double,
    val lng: Double,
)

data class LibraryItemRecord(
    @Embedded val item: LibraryItemEntity,
    @Relation(parentColumn = "place_id", entityColumn = "id")
    val place: PlaceEntity? = null,
    @Relation(
        entity = RouteEntity::class,
        parentColumn = "route_id",
        entityColumn = "id",
    )
    val route: RouteWithContent? = null,
)

data class RouteWithContent(
    @Embedded val route: RouteEntity,
    @Relation(parentColumn = "current_revision_id", entityColumn = "id")
    val currentRevision: RouteRevisionEntity? = null,
    @Relation(parentColumn = "current_revision_id", entityColumn = "route_revision_id")
    val waypoints: List<WaypointEntity> = emptyList(),
)
