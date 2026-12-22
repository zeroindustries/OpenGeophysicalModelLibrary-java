package geophysicalModelLibrary.terrain;


import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import geophysicalModelLibrary.geoid.GeoidModel;
import geophysicalModelLibrary.geoid.GriddedGeoidModel;
import geophysicalModelLibrary.grids.GridGeophysicalModel;



/**
 * Implements test methods for {@link GriddedAmslTerrainElevationModel}.
 * <p>
 * The file formats and the interpolation are tested in {@link geophysicalModelLibrary.grids.GridGeophysicalModelTest};
 * here it is checked that the elevations are the values of the grid, and that the factory pairs the dataset with its geoid.
 */
public class GriddedAmslTerrainElevationModelTest
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * A 3x3 corner-registered grid with cell size 1 degree, lower-left cell corner at (0,0), so the cell centers sit at
	 * longitudes / latitudes 0.5, 1.5, 2.5. The value of each cell is  column + 10 * ( row counted from the south ) ,
	 * written north row first. It serves as elevations, and as undulations for the geoids.
	 */
	private static final String GRID_3X3 =
			"ncols 3\n" +
			"nrows 3\n" +
			"xllcorner 0.0\n" +
			"yllcorner 0.0\n" +
			"cellsize 1.0\n" +
			"20 21 22\n" +
			"10 11 12\n" +
			"0 1 2\n";



	////////////////////////////////////////////////////////////////
	/// TEST METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Tests that the elevation at a position is the value the grid interpolates there.
	 */
	@Test
	void elevationIsTheValueOfTheGrid() throws IOException
	{
		GridGeophysicalModel grid = gridFrom( GRID_3X3 );
		GriddedAmslTerrainElevationModel model = GriddedAmslTerrainElevationModel.copernicusGlo30( grid , GriddedGeoidModel.egm2008( gridFrom( GRID_3X3 ) ) );
		double latitude = toRadians( 1.2 );
		double longitude = toRadians( 1.7 );
		assertEquals( grid.valueAt( latitude , longitude ) , model.elevationAboveMeanSeaLevelAt( latitude , longitude ) , 0.0 );
	}


	/**
	 * Tests that the Copernicus GLO-30 model is named, and gives the geoid it was created with.
	 */
	@Test
	void copernicusGlo30IsNamedAndKeepsItsGeoid() throws IOException
	{
		GeoidModel egm2008 = GriddedGeoidModel.egm2008( gridFrom( GRID_3X3 ) );
		GriddedAmslTerrainElevationModel model = GriddedAmslTerrainElevationModel.copernicusGlo30( gridFrom( GRID_3X3 ) , egm2008 );
		assertEquals( "COP30" , model.getModelName() );
		assertSame( egm2008 , model.getGeoidModel() );
	}


	/**
	 * Tests that the Copernicus GLO-30 model refuses a geoid other than EGM2008.
	 */
	@Test
	void copernicusGlo30RefusesAnotherGeoid() throws IOException
	{
		GeoidModel egm96 = GriddedGeoidModel.egm96( gridFrom( GRID_3X3 ) );
		GridGeophysicalModel grid = gridFrom( GRID_3X3 );
		assertThrows( IllegalArgumentException.class , () -> GriddedAmslTerrainElevationModel.copernicusGlo30( grid , egm96 ) );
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
