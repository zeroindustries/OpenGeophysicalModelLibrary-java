package geophysicalModelLibrary.terrain;


import geophysicalModelLibrary.referenceSystems.GeodeticReferenceSystem;



/**
 * Adapts an {@link AmslTerrainElevationModel} to the {@link HaeTerrainElevationModel} interface.
 * <p>
 * The HAE (Height Above Ellipsoid) elevation is the AMSL (Above Mean Sea Level) elevation plus the geoid undulation:
 * h = H + N ,
 * where the undulation  N  is the one of the geoid the AMSL elevations are measured from
 * ({@link AmslTerrainElevationModel#getGeoidModel()}), at the same latitude and longitude.
 * The heights are therefore measured from the ellipsoid that geoid is referred to.
 */
public class AmslToHaeTerrainElevationModelAdapter
	implements HaeTerrainElevationModel
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE VARIABLES
	////////////////////////////////////////////////////////////////

	/**
	 * Adapted terrain model, whose elevations are measured above mean sea level.
	 */
	private final AmslTerrainElevationModel adaptedTerrainElevationModel;



	////////////////////////////////////////////////////////////////
	/// PUBLIC CONSTRUCTORS
	////////////////////////////////////////////////////////////////

	/**
	 * Constructs an {@link AmslToHaeTerrainElevationModelAdapter}.
	 *
	 * @param adaptedTerrainElevationModel	terrain model whose elevations are measured above mean sea level.
	 */
	public AmslToHaeTerrainElevationModelAdapter( AmslTerrainElevationModel adaptedTerrainElevationModel )
	{
		this.adaptedTerrainElevationModel = adaptedTerrainElevationModel;
	}



	////////////////////////////////////////////////////////////////
	/// PUBLIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the name of the adapted model: the dataset is the same, only the vertical datum changes.
	 */
	public String getModelName()
	{
		return this.adaptedTerrainElevationModel.getModelName();
	}


	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the AMSL elevation of the adapted model plus the undulation of its geoid.
	 * It is NaN wherever either of them is.
	 */
	public double elevationAboveEllipsoidAt( double latitudeRadians , double longitudeRadians )
	{
		double elevationAboveMeanSeaLevel = this.adaptedTerrainElevationModel.elevationAboveMeanSeaLevelAt( latitudeRadians , longitudeRadians );  // [m]
		double geoidUndulation = this.adaptedTerrainElevationModel.getGeoidModel().undulationAt( latitudeRadians , longitudeRadians );  // [m]
		return elevationAboveMeanSeaLevel + geoidUndulation;
	}


	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the one the geoid of the adapted model is referred to.
	 */
	public GeodeticReferenceSystem getReferenceSystem()
	{
		return this.adaptedTerrainElevationModel.getGeoidModel().getReferenceSystem();
	}

}
