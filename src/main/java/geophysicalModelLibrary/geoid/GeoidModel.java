package geophysicalModelLibrary.geoid;


import geophysicalModelLibrary.GeophysicalModel;
import geophysicalModelLibrary.referenceSystems.GeodeticReferenceSystem;



/**
 * Represents a geoid: the equipotential surface of the gravity field that best fits mean sea level.
 * <p>
 * It gives the geoid undulation  N , the height of the geoid above the ellipsoid of a geodetic reference system.
 * The undulation relates the ellipsoidal height  h  to the orthometric height  H  (height above mean sea level):
 * h = H + N .
 * <p>
 * The undulation is a function of horizontal position only,
 * so the model is queried with a geodetic latitude and longitude (in radians).
 * Implementations differ in how they realize the geoid,
 * for example by interpolating a published grid of undulations, or by evaluating a spherical harmonic gravity model.
 * <p>
 * A height measured above mean sea level converts to an ellipsoidal height only with the geoid it was measured from.
 * The model name identifies that geoid (for example, "EGM2008"), so that the pairing can be checked.
 */
public interface GeoidModel
	extends GeophysicalModel
{
	/**
	 * Returns the geoid undulation at a geographic position, or {@link Double#NaN} where the model has no data
	 * (the position is outside the model's coverage).
	 *
	 * @param latitudeRadians	geodetic latitude. [rad]
	 * @param longitudeRadians	longitude. [rad]
	 * @return	height of the geoid above the ellipsoid of {@link #getReferenceSystem()}, or {@code NaN} if unavailable. [m]
	 */
	double undulationAt( double latitudeRadians , double longitudeRadians );


	/**
	 * Returns the geodetic reference system whose ellipsoid the undulation is measured from.
	 *
	 * @return	geodetic reference system of the undulation.
	 */
	GeodeticReferenceSystem getReferenceSystem();
	
}
