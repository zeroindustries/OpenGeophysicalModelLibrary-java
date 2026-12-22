package geophysicalModelLibrary.geoid;


import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import geophysicalModelLibrary.grids.GridGeophysicalModel;
import geophysicalModelLibrary.referenceSystems.Wgs84;



/**
 * Implements test methods for {@link GriddedGeoidModel}.
 * <p>
 * The file formats and the interpolation are tested in {@link geophysicalModelLibrary.grids.GridGeophysicalModelTest};
 * here it is checked that the undulations are the values of the grid, and that each factory names its geoid.
 * When the global NGA grids are present under {@code res/geoid/}, they are checked against the values GDAL reads from them.
 */
public class GriddedGeoidModelTest
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * A 2x2 grid of undulations around southern Spain, with cell size 1 degree,
	 * so the cell centers sit at latitudes 37.5 and 38.5, and longitudes -4.5 and -3.5. [m]
	 */
	private static final String GRID_2X2 =
			"ncols 2\n" +
			"nrows 2\n" +
			"xllcorner -5.0\n" +
			"yllcorner 37.0\n" +
			"cellsize 1.0\n" +
			"51.0 52.0\n" +
			"49.0 50.0\n";

	/**
	 * Global EGM2008 (2.5') and EGM96 (15') grids, as listed in Helios' {@code scripts/setup_data.sh},
	 * and their undulations at a grid node in southern Spain, as GDAL ({@code gdallocationinfo -wgs84}) reads them. [m]
	 * A registration error of one cell would change the value by centimeters to decimeters.
	 */
	private static final String EGM2008_PATH = "res/geoid/egm2008_2_5min.tif";
	private static final String EGM96_PATH = "res/geoid/egm96_15min.tif";
	private static final double NODE_LATITUDE_DEG = 37.75;
	private static final double NODE_LONGITUDE_DEG = -3.75;
	private static final double EGM2008_UNDULATION_AT_NODE_M = 50.118824005127;
	private static final double EGM96_UNDULATION_AT_NODE_M = 49.5855369567871;



	////////////////////////////////////////////////////////////////
	/// TEST METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Tests that the undulation at a position is the value the grid interpolates there.
	 */
	@Test
	void undulationIsTheValueOfTheGrid() throws IOException
	{
		GridGeophysicalModel grid = gridFrom( GRID_2X2 );
		GriddedGeoidModel model = GriddedGeoidModel.egm2008( grid );
		double latitude = toRadians( 37.8 );
		double longitude = toRadians( -3.8 );
		assertEquals( grid.valueAt( latitude , longitude ) , model.undulationAt( latitude , longitude ) , 0.0 );
	}


	/**
	 * Tests that the undulation is NaN where the grid has no data.
	 */
	@Test
	void undulationIsNaNOutsideTheGrid() throws IOException
	{
		GriddedGeoidModel model = GriddedGeoidModel.egm96( gridFrom( GRID_2X2 ) );
		assertTrue( Double.isNaN( model.undulationAt( toRadians( 40.0 ) , toRadians( -3.8 ) ) ) );
	}


	/**
	 * Tests that each factory names its geoid.
	 */
	@Test
	void factoriesNameTheGeoid() throws IOException
	{
		assertEquals( "EGM2008" , GriddedGeoidModel.egm2008( gridFrom( GRID_2X2 ) ).getModelName() );
		assertEquals( "EGM96" , GriddedGeoidModel.egm96( gridFrom( GRID_2X2 ) ).getModelName() );
	}


	/**
	 * Tests that the undulations are referred to the WGS84 ellipsoid.
	 */
	@Test
	void undulationsAreReferredToWgs84() throws IOException
	{
		assertTrue( GriddedGeoidModel.egm2008( gridFrom( GRID_2X2 ) ).getReferenceSystem() instanceof Wgs84 );
		assertTrue( GriddedGeoidModel.egm96( gridFrom( GRID_2X2 ) ).getReferenceSystem() instanceof Wgs84 );
	}


	/**
	 * Tests, when the global EGM2008 grid is present, that it reproduces the undulation GDAL reads at a grid node.
	 */
	@Test
	void globalEgm2008GridMatchesGdal() throws IOException
	{
		Assumptions.assumeTrue( Files.exists( Paths.get( EGM2008_PATH ) ) , "EGM2008 grid not present; skipping." );
		GriddedGeoidModel model = GriddedGeoidModel.egm2008( GridGeophysicalModel.fromTiffFilePath( EGM2008_PATH ) );
		assertEquals( EGM2008_UNDULATION_AT_NODE_M ,
				model.undulationAt( toRadians( NODE_LATITUDE_DEG ) , toRadians( NODE_LONGITUDE_DEG ) ) , 1.0e-6 );
	}


	/**
	 * Tests, when the global EGM96 grid is present, that it reproduces the undulation GDAL reads at a grid node.
	 */
	@Test
	void globalEgm96GridMatchesGdal() throws IOException
	{
		Assumptions.assumeTrue( Files.exists( Paths.get( EGM96_PATH ) ) , "EGM96 grid not present; skipping." );
		GriddedGeoidModel model = GriddedGeoidModel.egm96( GridGeophysicalModel.fromTiffFilePath( EGM96_PATH ) );
		assertEquals( EGM96_UNDULATION_AT_NODE_M ,
				model.undulationAt( toRadians( NODE_LATITUDE_DEG ) , toRadians( NODE_LONGITUDE_DEG ) ) , 1.0e-6 );
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Loads a grid from ESRI ASCII Grid text.
	 *
	 * @param gridText	ESRI ASCII Grid content.
	 * @return	grid loaded from the text.
	 * @throws IOException	if the text cannot be parsed.
	 */
	private static GridGeophysicalModel gridFrom( String gridText ) throws IOException
	{
		return GridGeophysicalModel.fromAscInputStream( new ByteArrayInputStream( gridText.getBytes( StandardCharsets.UTF_8 ) ) , "test_grid" );
	}

}
