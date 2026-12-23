package geophysicalModelLibrary.grids;


import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;



/**
 * Implements test methods for {@link GridGeophysicalModel}.
 * <p>
 * The interpolation, registration, and no-data behavior are checked against small hand-written ASCII grids, and, when
 * the bundled Copernicus GLO-30 GeoTIFF is present, the GeoTIFF loader is checked end to end against a value verified
 * with GDAL.
 */
public class GridGeophysicalModelTest
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * A 3x3 corner-registered grid with cell size 1 degree, lower-left cell corner at (0,0), so the cell centers sit at
	 * longitudes / latitudes 0.5, 1.5, 2.5. The value of each cell is  column + 10 * ( row counted from the south ) ,
	 * written north row first.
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

	/**
	 * A bundled Copernicus GLO-30 GeoTIFF and a point where GDAL ({@code gdallocationinfo -wgs84}) reports ~404.14 m,
	 * used to check the GeoTIFF loader end to end (decoding + georeferencing + registration).
	 */
	private static final String GEOTIFF_PATH = "res/terrain/output_hh.tif";
	private static final double GEOTIFF_CHECK_LATITUDE_DEG = 37.969166678;
	private static final double GEOTIFF_CHECK_LONGITUDE_DEG = -3.335277789;
	private static final double GEOTIFF_CHECK_ELEVATION = 404.14;



	////////////////////////////////////////////////////////////////
	/// TEST METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Tests that a query at a cell center returns that cell's stored value exactly.
	 */
	@Test
	void returnsCellValueAtCenters( @TempDir Path directory ) throws IOException
	{
		GridGeophysicalModel grid = gridFrom( directory , GRID_3X3 );
		assertEquals( 0.0 , grid.valueAt( toRadians( 0.5 ) , toRadians( 0.5 ) ) , 1.0e-9 );   // south-west cell
		assertEquals( 22.0 , grid.valueAt( toRadians( 2.5 ) , toRadians( 2.5 ) ) , 1.0e-9 );  // north-east cell
		assertEquals( 11.0 , grid.valueAt( toRadians( 1.5 ) , toRadians( 1.5 ) ) , 1.0e-9 );  // center cell
		assertEquals( 20.0 , grid.valueAt( toRadians( 2.5 ) , toRadians( 0.5 ) ) , 1.0e-9 );  // north-west cell
	}


	/**
	 * Tests bilinear interpolation along a column, along a row, and at the center of four cells.
	 */
	@Test
	void interpolatesBilinearly( @TempDir Path directory ) throws IOException
	{
		GridGeophysicalModel grid = gridFrom( directory , GRID_3X3 );
		// Halfway east between the south-west cell (0) and its east neighbor (1).
		assertEquals( 0.5 , grid.valueAt( toRadians( 0.5 ) , toRadians( 1.0 ) ) , 1.0e-9 );
		// Halfway north between the south-west cell (0) and the cell above it (10).
		assertEquals( 5.0 , grid.valueAt( toRadians( 1.0 ) , toRadians( 0.5 ) ) , 1.0e-9 );
		// Center of the four south-west cells: mean of 0, 1, 10, 11.
		assertEquals( 5.5 , grid.valueAt( toRadians( 1.0 ) , toRadians( 1.0 ) ) , 1.0e-9 );
	}


	/**
	 * Tests that positions outside the cell-center extent return NaN, while the extent edges are included.
	 */
	@Test
	void returnsNaNOutsideCoverage( @TempDir Path directory ) throws IOException
	{
		GridGeophysicalModel grid = gridFrom( directory , GRID_3X3 );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 0.5 ) , toRadians( 0.0 ) ) ) , "west of the westernmost cell center" );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 3.0 ) , toRadians( 0.5 ) ) ) , "north of the northernmost cell center" );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 0.5 ) , toRadians( 2.5001 ) ) ) , "just east of the easternmost cell center" );
		// The extent edges themselves are valid.
		assertEquals( 2.0 , grid.valueAt( toRadians( 0.5 ) , toRadians( 2.5 ) ) , 1.0e-9 );
	}


	/**
	 * Tests that a grid whose columns span the whole circle of longitude interpolates across the antimeridian, between its
	 * easternmost and westernmost columns, and covers one turn of longitude east of its westernmost cell center.
	 */
	@Test
	void wrapsAroundTheAntimeridianWhenGlobal( @TempDir Path directory ) throws IOException
	{
		// Cell centers at longitudes -180 / -90 / 0 / 90 and latitudes -90 / 0 / 90; each column holds one value.
		String gridText =
				"ncols 4\n" +
				"nrows 3\n" +
				"xllcenter -180.0\n" +
				"yllcenter -90.0\n" +
				"cellsize 90.0\n" +
				"0 10 20 30\n" +
				"0 10 20 30\n" +
				"0 10 20 30\n";
		GridGeophysicalModel grid = gridFrom( directory , gridText );
		assertEquals( 25.0 , grid.valueAt( 0.0 , toRadians( 45.0 ) ) , 1.0e-9 , "between two inner columns" );
		assertEquals( 15.0 , grid.valueAt( 0.0 , toRadians( 135.0 ) ) , 1.0e-9 , "between the easternmost and westernmost columns" );
		assertEquals( 0.0 , grid.valueAt( 0.0 , toRadians( 180.0 ) ) , 1.0e-9 , "at 180°, the westernmost column" );
		assertEquals( 0.0 , grid.valueAt( 0.0 , toRadians( -180.0 ) ) , 1.0e-9 , "at -180°, the westernmost column" );
		assertTrue( Double.isNaN( grid.valueAt( 0.0 , toRadians( 225.0 ) ) ) , "beyond one turn east of the westernmost cell center" );
		assertEquals( 4 , grid.columnCount() , "the columns of the file, without the repeated one" );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 90.1 ) , 0.0 ) ) , "north of the northernmost cell center" );
	}


	/**
	 * Tests that a no-data cell yields NaN at its center and wherever its interpolation stencil is touched, while a cell
	 * whose whole stencil is valid returns its value. (Under the conservative no-data rule, any cell bordering the void
	 * is NaN, so the valid probe is placed away from the no-data corner.)
	 */
	@Test
	void honorsNoDataValue( @TempDir Path directory ) throws IOException
	{
		// 3x3 with cell centers at 0.5 / 1.5 / 2.5 and the no-data value at the north-east corner cell.
		String gridText =
				"ncols 3\n" +
				"nrows 3\n" +
				"xllcorner 0.0\n" +
				"yllcorner 0.0\n" +
				"cellsize 1.0\n" +
				"NODATA_value -9999\n" +
				"20 21 -9999\n" +
				"10 11 12\n" +
				"0 1 2\n";
		GridGeophysicalModel grid = gridFrom( directory , gridText );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 2.5 ) , toRadians( 2.5 ) ) ) , "the no-data cell center" );
		assertTrue( Double.isNaN( grid.valueAt( toRadians( 2.0 ) , toRadians( 2.0 ) ) ) , "a stencil touching the no-data cell" );
		assertEquals( 10.0 , grid.valueAt( toRadians( 1.5 ) , toRadians( 0.5 ) ) , 1.0e-9 , "a cell center whose stencil avoids the void" );
	}


	/**
	 * Tests that a center-registered grid places its cells half a cell differently from a corner-registered one.
	 */
	@Test
	void supportsCenterRegistration( @TempDir Path directory ) throws IOException
	{
		String gridText =
				"ncols 2\n" +
				"nrows 1\n" +
				"xllcenter 10.0\n" +
				"yllcenter 20.0\n" +
				"cellsize 2.0\n" +
				"100 200\n";
		GridGeophysicalModel grid = gridFrom( directory , gridText );
		assertEquals( 100.0 , grid.valueAt( toRadians( 20.0 ) , toRadians( 10.0 ) ) , 1.0e-9 );
		assertEquals( 150.0 , grid.valueAt( toRadians( 20.0 ) , toRadians( 11.0 ) ) , 1.0e-9 );
	}


	/**
	 * Tests that a grid loaded from a file is named after the file, without its directory and its extension.
	 */
	@Test
	void isNamedAfterItsFile( @TempDir Path directory ) throws IOException
	{
		GridGeophysicalModel grid = gridFrom( directory , GRID_3X3 );
		assertEquals( "grid" , grid.getModelName() );
	}


	/**
	 * Tests, when the bundled Copernicus GLO-30 GeoTIFF is present, that the GeoTIFF loader reproduces the elevation
	 * GDAL reports at a known point. This exercises TIFF decoding and the georeferencing/registration together: an
	 * off-by-a-cell registration error would move the sampled value by metres and fail this check.
	 */
	@Test
	void loadsGeoTiffAndMatchesGdal() throws IOException
	{
		Assumptions.assumeTrue( Files.exists( Paths.get( GEOTIFF_PATH ) ) , "GeoTIFF not present; skipping." );
		GridGeophysicalModel grid = GridGeophysicalModel.fromTiffFilePath( GEOTIFF_PATH );
		assertTrue( grid.columnCount() > 0 && grid.rowCount() > 0 , "empty GeoTIFF grid" );
		double elevation = grid.valueAt(
				toRadians( GEOTIFF_CHECK_LATITUDE_DEG ) , toRadians( GEOTIFF_CHECK_LONGITUDE_DEG ) );
		assertEquals( GEOTIFF_CHECK_ELEVATION , elevation , 0.5 ,
				"GeoTIFF elevation at the GDAL-checked point (off by a cell => registration/decode error)" );
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Writes the given ESRI ASCII Grid text to a temporary file and loads a grid from it.
	 *
	 * @param directory	temporary directory to write into.
	 * @param gridText	ESRI ASCII Grid content.
	 * @return	grid loaded from the written file.
	 * @throws IOException	if the file cannot be written or parsed.
	 */
	private static GridGeophysicalModel gridFrom( Path directory , String gridText ) throws IOException
	{
		Path file = directory.resolve( "grid.asc" );
		Files.write( file , gridText.getBytes( StandardCharsets.UTF_8 ) );
		return GridGeophysicalModel.fromAscFilePath( file.toString() );
	}

}
