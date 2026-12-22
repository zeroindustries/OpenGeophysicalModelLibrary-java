package geophysicalModelLibrary.terrain;


import geophysicalModelLibrary.GeophysicalModel;
import geophysicalModelLibrary.geoid.GeoidModel;



/**
 * Represents a digital elevation model whose heights are AMSL (Above Mean Sea Level);
 * the heights are orthometric heights, measured from a geoid.
 * <p>
 * An elevation is a function of horizontal position only,
 * so the model is queried with a geographic latitude and longitude (in radians).
 * <p>
 * Mean sea level is not a single surface: each dataset realizes it with a geoid model or a national vertical datum.
 * For example, Copernicus GLO-30 uses EGM2008, while SRTM, NASADEM and AW3D30 use EGM96.
 * So each model gives the geoid its heights are measured from (see {@link #getGeoidModel()}),
 * because converting them to ellipsoidal heights ( h = H + N ) needs the undulation  N  of that same geoid.
 * Each implementation also documents the surface it describes
 * (bare earth, or the visible surface including vegetation and buildings).
 *
 * @see HaeTerrainElevationModel
 */
public interface AmslTerrainElevationModel
	extends GeophysicalModel
{
	/**
	 * Returns the AMSL (Above Mean Sea Level) terrain elevation at a geographic position:
	 * its orthometric height, measured from the geoid of {@link #getGeoidModel()}.
	 * It is {@link Double#NaN} where the model has no data
	 * (the position is outside the model's coverage, or the data contains a no-data value).
	 *
	 * @param latitudeRadians	geodetic latitude. [rad]
	 * @param longitudeRadians	longitude. [rad]
	 * @return	AMSL elevation, measured from the geoid of {@link #getGeoidModel()}, or {@code NaN} if unavailable. [m]
	 */
	double elevationAboveMeanSeaLevelAt( double latitudeRadians , double longitudeRadians );


	/**
	 * Returns the geoid the elevations are measured from: the one that defines this model's mean sea level.
	 *
	 * @return	geoid the elevations are measured from.
	 */
	GeoidModel getGeoidModel();
	
}
