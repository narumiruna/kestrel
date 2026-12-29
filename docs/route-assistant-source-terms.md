# Route assistant source terms

Reviewed against public source documentation on 2026-10-28. This records the supported data flow, not a provider endorsement or a guarantee of future terms.

## Supported capture sources

`plain`, `dark`, and `terrain` use the same OpenStreetMap standard raster source. Capture reuses a rendered frame; it does not fetch tiles, prefetch another area, query map features, or download a dataset.

Official evidence:

- [OSM copyright and license](https://www.openstreetmap.org/copyright): ODbL permits copying, transmitting, and adapting data with attribution and applicable share-alike obligations.
- [OSMF legal FAQ](https://osmfoundation.org/wiki/Licence/Licence_and_Legal_FAQ), sections 1.3 and 1.8.1: use for any purpose is permitted; an attributed screenshot in a digital publication is permitted. Put the copyright notice on the image and identify `openstreetmap.org/copyright`.
- [Attribution Guidelines](https://osmfoundation.org/wiki/Licence/Attribution_Guidelines), static images, routing engines, and machine learning: attribute static images and the application. The routing safe harbour does not require attribution on each instruction unless the result forms a Derivative Database. The machine-learning example concerns training; it is not a source-specific ban on sending an attributed screenshot for inference. Recreating substantial OSM data remains subject to ODbL.
- [Standard tile policy](https://operations.osmfoundation.org/policies/tiles/): normal rendering must keep attribution, browser Referer, identification, and HTTP cache behavior. Bulk download, prefetch, and default cache bypass are prohibited. Availability is best effort. OSMF can block access; the open-data license does not supply commercial hosting capacity.

The content license, not the ability to export the canvas, permits this use: sending one attributed, user-selected screenshot for transient visual inference. Kestrel does not create a training dataset or reconstruct a road database. Users who redistribute derived data must comply with the applicable ODbL obligations. This feature does not grant a different license to OSM content.

## Attribution after Apply and Save

The PNG contains `© OpenStreetMap contributors` and the full copyright URL in a separate footer. Route editing and preview maps keep an OSM attribution link even when their base style changes. Keep Android's native attribution control visible.

Because capture uses only OSM-derived imagery, the application can retain route attribution without storing images or adding route provenance fields. Public route consumers must keep the source credit and meet the applicable ODbL obligations. Review any source with different persistence requirements separately before enabling it.

## Disabled source

`satellite` uses [Esri World Imagery](https://www.arcgis.com/home/item.html?id=10df2279f9684e4a9f6a7f08febac2a9). [Esri legal terms](https://www.esri.com/en-us/legal/terms/full-master-agreement) and [data attribution terms](https://www.esri.com/en-us/legal/terms/data-attributions) do not, by themselves, establish permission for this application's MapLibre screenshot-to-model and derived-path flow.

Satellite capture remains disabled because permission to transfer images and derive paths is unresolved. A restriction on AI training does not by itself establish a ban on inference. Before enabling capture, the source or account owner must obtain the required supplier permissions and resolve output attribution. The review involved no account action or supplier request.

## AI provider and retention

Users supply their own provider credentials. No shared AI account or routing/search supplier is used. Each run requires confirmation of the exact screenshot and disclosure of precise-position exposure, possible image charges, and provider retention.

Kestrel keeps assistant prompts and images only in memory for the editor session. Manual Save stores approved route geometry. Asking the SDK not to cache prompts does not guarantee upstream deletion or prevent training. Account owners must check their chosen provider's current product/account terms.

Neither a disconnected stream nor local cancellation proves that the provider stopped processing. Cancellation does not guarantee that the provider will waive charges or delete data. Fixture verification does not include live inference or changes to provider account permissions.
