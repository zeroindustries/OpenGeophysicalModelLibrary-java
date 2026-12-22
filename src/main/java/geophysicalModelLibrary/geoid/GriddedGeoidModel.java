package geophysicalModelLibrary.geoid;


import geophysicalModelLibrary.grids.GridGeophysicalModel;
import geophysicalModelLibrary.referenceSystems.GeodeticReferenceSystem;
import geophysicalModelLibrary.referenceSystems.Wgs84;



/**
 * A {@link GeoidModel} that interpolates a published grid of geoid undulations.
 * <p>
 * The U.S. National Geospatial-Intelligence Agency (NGA) publishes the undulations of its Earth Gravitational Models
 * as grids, referred to the WGS84 ellipsoid:
 * EGM2008 at 1' and 2.5' spacing, and EGM96 at 15' spacing.
 * PROJ redistributes them as GeoTIFF files ({@code us_nga_egm08_25.tif} and {@code us_nga_egm96_15.tif},
 * from <a href="https://cdn.proj.org">https://cdn.proj.org</a>).
 * Unlike the height anomaly a spherical harmonic model gives from its coefficients alone,
 * these grids hold the geoid undulation itself, corrected for the topographic masses on land.
 * They are the realization of the geoid that datasets referenced to EGM2008 or EGM96 are measured from.
 * <p>
 * The grid is loaded with {@link GridGeophysicalModel}, whose bilinear interpolation answers the queries.
 * PROJ compresses them with the floating-point predictor, which the JDK TIFF reader rejects,
 * so they are written uncompressed first,
 * for example with {@code gdal_translate -co COMPRESS=NONE us_nga_egm08_25.tif egm2008_2_5min.tif}.
 * The global EGM2008 grid then takes about 150 MB of memory;
 * a crop to the area of operation ({@code -projwin <west> <north> <east> <south>}) takes a fraction of it.
 * <p>
 * The file does not say which geoid it holds, so the factory method that loads it does
 * ({@link #egm2008(GridGeophysicalModel)} or {@link #egm96(GridGeophysicalModel)}): it names the model, as {@link #getModelName()} returns it.
 */
public class GriddedGeoidModel
	implements GeoidModel
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE VARIABLES
	////////////////////////////////////////////////////////////////

	/**
	 * Grid of geoid undulations. [m]
	 */
	private final GridGeophysicalModel grid;

	/**
	 * Name of the geoid the grid holds, as returned by {@link #getModelName()}.
	 */
	private final String modelName;

	/**
	 * Geodetic reference system whose ellipsoid the undulations are measured from.
	 */
	private final GeodeticReferenceSystem referenceSystem;



	////////////////////////////////////////////////////////////////
	/// PUBLIC STATIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Creates the model of the EGM2008 geoid from a grid of its undulations, referred to the WGS84 ellipsoid.
	 *
	 * @param grid	grid of EGM2008 geoid undulations, such as a crop of {@code us_nga_egm08_25.tif}. [m]
	 * @return	model named "EGM2008".
	 */
	public static GriddedGeoidModel egm2008( GridGeophysicalModel grid )
	{
		return new GriddedGeoidModel( grid , "EGM2008" , new Wgs84() );
	}


	/**
	 * Creates the model of the EGM96 geoid from a grid of its undulations, referred to the WGS84 ellipsoid.
	 *
	 * @param grid	grid of EGM96 geoid undulations, such as a crop of {@code us_nga_egm96_15.tif}. [m]
	 * @return	model named "EGM96".
	 */
	public static GriddedGeoidModel egm96( GridGeophysicalModel grid )
	{
		return new GriddedGeoidModel( grid , "EGM96" , new Wgs84() );
	}



	////////////////////////////////////////////////////////////////
	/// PUBLIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the name the factory method gave: "EGM2008" or "EGM96".
	 */
	public String getModelName()
	{
		return this.modelName;
	}


	/**
	 * {@inheritDoc}
	 * <p>
	 * The undulation is bilinearly interpolated among the four grid nodes surrounding the position.
	 */
	public double undulationAt( double latitudeRadians , double longitudeRadians )
	{
		return this.grid.valueAt( latitudeRadians , longitudeRadians );
	}


	/**
	 * {@inheritDoc}
	 * <p>
	 * It is WGS84.
	 */
	public GeodeticReferenceSystem getReferenceSystem()
	{
		return this.referenceSystem;
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTRUCTORS
	////////////////////////////////////////////////////////////////

	/**
	 * Constructs a {@link GriddedGeoidModel}.
	 *
	 * @param grid				grid of geoid undulations. [m]
	 * @param modelName			name of the geoid the grid holds.
	 * @param referenceSystem	geodetic reference system whose ellipsoid the undulations are measured from.
	 */
	private GriddedGeoidModel( GridGeophysicalModel grid , String modelName , GeodeticReferenceSystem referenceSystem )
	{
		this.grid = grid;
		this.modelName = modelName;
		this.referenceSystem = referenceSystem;
	}

}
