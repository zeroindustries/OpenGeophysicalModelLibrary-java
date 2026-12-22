package geophysicalModelLibrary.terrain;


import geophysicalModelLibrary.geoid.GeoidModel;
import geophysicalModelLibrary.grids.GridGeophysicalModel;



/**
 * An {@link AmslTerrainElevationModel} backed by a single regular grid of elevation samples loaded from a raster file.
 * <p>
 * The file formats, the registration of the grid, and the bilinear interpolation are those of {@link GridGeophysicalModel}.
 * Positions outside the cell-center extent, or whose interpolation stencil touches a no-data cell, return {@link Double#NaN}.
 * <p>
 * The file does not say which dataset it holds, nor which geoid its elevations are measured from,
 * so the factory method that creates the model does: it names the dataset, and checks that the geoid given is its own.
 */
public class GriddedAmslTerrainElevationModel
	implements AmslTerrainElevationModel
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * Name of the geoid the Copernicus GLO-30 elevations are measured from, as {@link GeoidModel#getModelName()} returns it.
	 */
	private static final String COPERNICUS_GLO30_GEOID_MODEL_NAME = "EGM2008";



	////////////////////////////////////////////////////////////////
	/// PRIVATE VARIABLES
	////////////////////////////////////////////////////////////////

	/**
	 * Grid of elevations above mean sea level. [m]
	 */
	private final GridGeophysicalModel grid;

	/**
	 * Name of the dataset the grid holds, as returned by {@link #getModelName()}.
	 */
	private final String modelName;

	/**
	 * Geoid the elevations are measured from.
	 */
	private final GeoidModel geoidModel;



	////////////////////////////////////////////////////////////////
	/// PUBLIC STATIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Creates the model of a grid of the Copernicus GLO-30 (COP30) dataset.
	 * <p>
	 * As distributed by <a href="https://opentopography.org">OpenTopography</a>,
	 * its values are a Digital Surface Model (they include vegetation and buildings, not bare earth),
	 * measured above mean sea level as defined by the EGM2008 geoid.
	 *
	 * @param grid			grid of Copernicus GLO-30 elevations. [m]
	 * @param geoidModel	EGM2008 geoid, which the elevations are measured from.
	 * @return	model named "COP30".
	 * @throws IllegalArgumentException	if the geoid is not EGM2008.
	 */
	public static GriddedAmslTerrainElevationModel copernicusGlo30( GridGeophysicalModel grid , GeoidModel geoidModel )
	{
		if( !COPERNICUS_GLO30_GEOID_MODEL_NAME.equals( geoidModel.getModelName() ) ) {
			throw new IllegalArgumentException( "Copernicus GLO-30 elevations are measured from the " + COPERNICUS_GLO30_GEOID_MODEL_NAME
					+ " geoid, but the geoid model given is " + geoidModel.getModelName() + "." );
		}
		return new GriddedAmslTerrainElevationModel( grid , "COP30" , geoidModel );
	}



	////////////////////////////////////////////////////////////////
	/// PUBLIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the name the factory method gave, such as "COP30".
	 */
	public String getModelName()
	{
		return this.modelName;
	}


	/**
	 * {@inheritDoc}
	 * <p>
	 * The elevation is bilinearly interpolated among the four cell centers surrounding the position.
	 */
	public double elevationAboveMeanSeaLevelAt( double latitudeRadians , double longitudeRadians )
	{
		return this.grid.valueAt( latitudeRadians , longitudeRadians );
	}


	/**
	 * {@inheritDoc}
	 */
	public GeoidModel getGeoidModel()
	{
		return this.geoidModel;
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTRUCTORS
	////////////////////////////////////////////////////////////////

	/**
	 * Constructs a model over a grid of elevations above mean sea level.
	 *
	 * @param grid			grid of elevations above mean sea level. [m]
	 * @param modelName		name of the dataset the grid holds.
	 * @param geoidModel	geoid the elevations are measured from.
	 */
	private GriddedAmslTerrainElevationModel( GridGeophysicalModel grid , String modelName , GeoidModel geoidModel )
	{
		this.grid = grid;
		this.modelName = modelName;
		this.geoidModel = geoidModel;
	}

}
