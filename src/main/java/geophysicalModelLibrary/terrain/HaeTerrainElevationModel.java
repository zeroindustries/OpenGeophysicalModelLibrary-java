package geophysicalModelLibrary.terrain;


import geophysicalModelLibrary.GeophysicalModel;
import geophysicalModelLibrary.referenceSystems.GeodeticReferenceSystem;



/**
 * Represents a digital elevation model whose heights are HAE (Height Above Ellipsoid);
 * the heights are measured above a reference ellipsoid.
 * <p>
 * An elevation is a function of horizontal position only,
 * so the model is queried with a geographic latitude and longitude (in radians).
 * <p>
 * Ellipsoidal heights can be compared directly with an ellipsoidal height estimate, such as a GNSS height,
 * without a geoid model, as long as both are measured from the same ellipsoid (see {@link #getReferenceSystem()}).
 * Some datasets provide them natively (for example the TanDEM-X DEM, ArcticDEM, REMA, or GNSS-referenced drone surveys).
 * A dataset measured above mean sea level provides them through a conversion with the geoid it is measured from.
 * Each implementation documents the surface it describes
 * (bare earth, or the visible surface including vegetation and buildings).
 *
 * @see AmslTerrainElevationModel
 */
public interface HaeTerrainElevationModel
	extends GeophysicalModel
{
	/**
	 * Returns the HAE (Height Above Ellipsoid) terrain elevation at a geographic position:
	 * its height above the ellipsoid of {@link #getReferenceSystem()}.
	 * It is {@link Double#NaN} where the model has no data
	 * (the position is outside the model's coverage, or the data contains a no-data value).
	 *
	 * @param latitudeRadians	geodetic latitude. [rad]
	 * @param longitudeRadians	longitude. [rad]
	 * @return	HAE elevation, measured from the ellipsoid of {@link #getReferenceSystem()}, or {@code NaN} if unavailable. [m]
	 */
	double elevationAboveEllipsoidAt( double latitudeRadians , double longitudeRadians );


	/**
	 * Returns the geodetic reference system whose ellipsoid the heights are measured from.
	 *
	 * @return	geodetic reference system of the heights.
	 */
	GeodeticReferenceSystem getReferenceSystem();
	
}
