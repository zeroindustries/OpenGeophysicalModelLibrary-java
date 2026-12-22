package geophysicalModelLibrary.terrain;


import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import geophysicalModelLibrary.geoid.GeoidModel;
import geophysicalModelLibrary.geoid.GriddedGeoidModel;
import geophysicalModelLibrary.grids.GridGeophysicalModel;



/**
 * Implements test methods for {@link AmslToHaeTerrainElevationModelAdapter}.
 */
public class AmslToHaeTerrainElevationModelAdapterTest
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * A 2x2 grid of terrain elevations above mean sea level, with cell size 1 degree,
	 * so the cell centers sit at latitudes and longitudes 0.5 and 1.5. [m]
	 */
	private static final String ELEVATION_GRID =
			"ncols 2\n" +
			"nrows 2\n" +
			"xllcorner 0.0\n" +
			"yllcorner 0.0\n" +
			"cellsize 1.0\n" +
			"300 400\n" +
			"100 200\n";

	/**
	 * A 2x2 grid of geoid undulations over the same cells. [m]
	 */
	private static final String UNDULATION_GRID =
			"ncols 2\n" +
			"nrows 2\n" +
			"xllcorner 0.0\n" +
			"yllcorner 0.0\n" +
			"cellsize 1.0\n" +
			"53 54\n" +
			"51 52\n";



	////////////////////////////////////////////////////////////////
	/// TEST METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Tests that the HAE elevation is the AMSL elevation plus the undulation of the terrain's geoid, at the same position.
	 */
	@Test
	void heightAboveEllipsoidIsElevationPlusUndulation() throws IOException
	{
		GeoidModel geoid = GriddedGeoidModel.egm2008( gridFrom( UNDULATION_GRID ) );
		AmslTerrainElevationModel amslTerrain = GriddedAmslTerrainElevationModel.copernicusGlo30( gridFrom( ELEVATION_GRID ) , geoid );
		AmslToHaeTerrainElevationModelAdapter haeTerrain = new AmslToHaeTerrainElevationModelAdapter( amslTerrain );
		double latitude = toRadians( 0.8 );
		double longitude = toRadians( 1.3 );
		assertEquals( amslTerrain.elevationAboveMeanSeaLevelAt( latitude , longitude ) + geoid.undulationAt( latitude , longitude ) ,
				haeTerrain.elevationAboveEllipsoidAt( latitude , longitude ) , 0.0 );
	}


	/**
	 * Tests that the HAE elevation is NaN where the terrain has no data.
	 */
	@Test
	void heightAboveEllipsoidIsNaNWithoutTerrain() throws IOException
	{
		GeoidModel geoid = GriddedGeoidModel.egm2008( gridFrom( UNDULATION_GRID ) );
		AmslToHaeTerrainElevationModelAdapter haeTerrain = new AmslToHaeTerrainElevationModelAdapter(
				GriddedAmslTerrainElevationModel.copernicusGlo30( gridFrom( ELEVATION_GRID ) , geoid ) );
		assertTrue( Double.isNaN( haeTerrain.elevationAboveEllipsoidAt( toRadians( 5.0 ) , toRadians( 1.0 ) ) ) );
	}


	/**
	 * Tests that the adapter keeps the name of the dataset, and the ellipsoid of the terrain's geoid.
	 */
	@Test
	void keepsTheNameAndTheEllipsoidOfTheGeoid() throws IOException
	{
		GeoidModel geoid = GriddedGeoidModel.egm2008( gridFrom( UNDULATION_GRID ) );
		AmslToHaeTerrainElevationModelAdapter haeTerrain = new AmslToHaeTerrainElevationModelAdapter(
				GriddedAmslTerrainElevationModel.copernicusGlo30( gridFrom( ELEVATION_GRID ) , geoid ) );
		assertEquals( "COP30" , haeTerrain.getModelName() );
		assertSame( geoid.getReferenceSystem() , haeTerrain.getReferenceSystem() );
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
