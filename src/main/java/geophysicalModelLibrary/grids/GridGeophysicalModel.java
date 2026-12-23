package geophysicalModelLibrary.grids;


import java.awt.image.Raster;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.plugins.tiff.TIFFField;
import javax.imageio.stream.ImageInputStream;

import geophysicalModelLibrary.GeophysicalModel;



/**
 * Regular grid of samples over geographic latitude and longitude, loaded from a raster file,
 * and queried by bilinear interpolation.
 * <p>
 * It is what grid-based models share, such as a terrain elevation model or a geoid model:
 * the grid only stores and interpolates numbers, and the model that holds it gives them their meaning and unit.
 * Its model name is the name of the file it was loaded from, without the directory and the extension
 * (for example "egm2008_2_5min"), or the name given when it is loaded from a stream.
 * <p>
 * Two file formats are supported, both describing the same thing — a rectangular grid of values at a
 * constant cell spacing — and both reduced to the same internal representation:
 * <ul>
 * <li> <b>ESRI ASCII Grid</b> ({@code .asc}, a.k.a. Arc/Info ASCII Grid), loaded with {@link #fromAscFilePath}: a
 *      plain-text header ({@code ncols}, {@code nrows}, a lower-left {@code xll}/{@code yll} corner or center, and
 *      {@code cellsize}, with an optional {@code NODATA_value}) followed by the values in row-major order, north row
 *      first.
 * <li> <b>GeoTIFF</b> ({@code .tif}), loaded with {@link #fromTiffFilePath}: read through the JDK's ImageIO TIFF
 *      reader; the grid geometry comes from the {@code ModelPixelScale} and {@code ModelTiepoint} tags, whether the
 *      value sits at the pixel center or the pixel node from {@code GTRasterTypeGeoKey}, and the no-data value from the
 *      {@code GDAL_NODATA} tag.
 * </ul>
 * A query is answered by bilinear interpolation among the four surrounding cell centers. Positions outside the
 * cell-center extent, or whose interpolation stencil touches a no-data cell, return {@link Double#NaN}.
 * <p>
 * Coordinates are geographic longitude (x) and latitude (y) on WGS84. Files store the grid geometry in degrees, but
 * this class's public geographic API (the {@link #valueAt} query and the {@link #latitudeOfRow} /
 * {@link #longitudeOfColumn} / {@link #cellSizeRadians} accessors) is in radians; the geometry is converted to radians
 * on load. Only square cells (equal latitude and longitude spacing) are supported.
 * A grid whose columns span the whole circle of longitude wraps around at the antimeridian: a position between its
 * easternmost and westernmost cell centers is interpolated between those two columns. Such a grid covers one turn of
 * longitude east of its westernmost cell center, so every longitude in [-180°, 180°] when that center is at -180°, as
 * in the EGM2008 and EGM96 grids. Any other grid answers {@link Double#NaN} west of its westernmost and east of its
 * easternmost cell centers.
 */
public class GridGeophysicalModel
	implements GeophysicalModel
{
	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTANTS
	////////////////////////////////////////////////////////////////

	/**
	 * GeoTIFF tag numbers and the {@code GTRasterTypeGeoKey} code for a point-registered raster.
	 */
	private static final int TAG_MODEL_PIXEL_SCALE = 33550;
	private static final int TAG_MODEL_TIEPOINT = 33922;
	private static final int TAG_GEO_KEY_DIRECTORY = 34735;
	private static final int TAG_GDAL_NODATA = 42113;
	private static final int GEO_KEY_RASTER_TYPE = 1025;
	private static final int RASTER_PIXEL_IS_POINT = 2;



	////////////////////////////////////////////////////////////////
	/// PRIVATE VARIABLES
	////////////////////////////////////////////////////////////////

	/**
	 * Name of the grid, as returned by {@link #getModelName()}.
	 */
	private final String modelName;

	/**
	 * Number of columns (west-east) and rows (north-south) of the grid.
	 */
	private final int columnCount;
	private final int rowCount;

	/**
	 * Cell size (grid spacing), the same in both directions. [rad]
	 */
	private final double cellSize;

	/**
	 * Longitude of the center of the westernmost column, and latitude of the center of the northernmost row. [rad]
	 */
	private final double westCenterLongitude;
	private final double northCenterLatitude;

	/**
	 * Furthest fractional column, counted from the westernmost one, that a query may reach: {@link #columnCount} for a
	 * grid that wraps around in longitude, whose column after the last is the first again, and {@code columnCount - 1}
	 * otherwise.
	 */
	private final int lastReachableColumn;

	/**
	 * Values in row-major order, north row first, in the unit of the file; no-data cells are stored as {@link Float#NaN}.
	 */
	private final float[] values;



	////////////////////////////////////////////////////////////////
	/// PUBLIC STATIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Creates a grid from an ESRI ASCII Grid ({@code .asc}) file.
	 *
	 * @param filePath	path to the {@code .asc} file.
	 * @return	grid loaded from the file, named after it.
	 * @throws IOException	if the file cannot be found, read, or parsed.
	 */
	public static GridGeophysicalModel fromAscFilePath( String filePath ) throws IOException
	{
		return GridGeophysicalModel.fromAscInputStream( new FileInputStream( filePath ) , modelNameOf( filePath ) );
	}


	/**
	 * Creates a grid from an ESRI ASCII Grid stream. The stream is read fully and closed.
	 *
	 * @param gridStream	stream that provides the ESRI ASCII Grid contents.
	 * @param modelName	name of the grid, as {@link #getModelName()} returns it.
	 * @return	grid loaded from the stream.
	 * @throws IOException	if the stream cannot be read or parsed.
	 */
	public static GridGeophysicalModel fromAscInputStream( InputStream gridStream , String modelName ) throws IOException
	{
		try( BufferedReader reader = new BufferedReader( new InputStreamReader( gridStream , StandardCharsets.UTF_8 ) ) ) {
			return readAsciiGrid( reader , modelName );
		}
	}


	/**
	 * Creates a grid from a GeoTIFF ({@code .tif}) file.
	 *
	 * @param filePath	path to the {@code .tif} file.
	 * @return	grid loaded from the file, named after it.
	 * @throws IOException	if the file cannot be found, read, or parsed.
	 */
	public static GridGeophysicalModel fromTiffFilePath( String filePath ) throws IOException
	{
		ImageInputStream input = ImageIO.createImageInputStream( new File( filePath ) );
		if( input == null ) {
			throw new IOException( "Could not open a GeoTIFF image stream for " + filePath );
		}
		return readGeoTiff( input , modelNameOf( filePath ) );
	}


	/**
	 * Creates a grid from a GeoTIFF stream. The stream is read fully and closed.
	 *
	 * @param tiffStream	stream that provides the GeoTIFF contents.
	 * @param modelName	name of the grid, as {@link #getModelName()} returns it.
	 * @return	grid loaded from the stream.
	 * @throws IOException	if the stream cannot be read or parsed.
	 */
	public static GridGeophysicalModel fromTiffInputStream( InputStream tiffStream , String modelName ) throws IOException
	{
		ImageInputStream input = ImageIO.createImageInputStream( tiffStream );
		if( input == null ) {
			throw new IOException( "Could not open a GeoTIFF image stream." );
		}
		return readGeoTiff( input , modelName );
	}



	////////////////////////////////////////////////////////////////
	/// PUBLIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * {@inheritDoc}
	 * <p>
	 * It is the name of the file the grid was loaded from, or the name given with the stream.
	 */
	public String getModelName()
	{
		return this.modelName;
	}


	/**
	 * Returns the value at a geographic position, bilinearly interpolated among the four cell centers surrounding it,
	 * or {@link Double#NaN} where the grid has no data
	 * (the position is outside the cell-center extent, or one of the four cells has no data).
	 *
	 * @param latitudeRadians	geodetic latitude. [rad]
	 * @param longitudeRadians	longitude. [rad]
	 * @return	interpolated value in the unit of the file, or {@code NaN} if unavailable.
	 */
	public double valueAt( double latitudeRadians , double longitudeRadians )
	{
		// Fractional column (west to east) and row (north to south) in cell-center coordinates.
		double fractionalColumn = ( longitudeRadians - this.westCenterLongitude ) / this.cellSize;
		double fractionalRow = ( this.northCenterLatitude - latitudeRadians ) / this.cellSize;
		if(  fractionalColumn < 0.0  ||  this.lastReachableColumn < fractionalColumn
			||  fractionalRow < 0.0  ||  this.rowCount - 1 < fractionalRow  ) {
			return Double.NaN;
		}

		int columnStep0 = (int) Math.floor( fractionalColumn );
		int row0 = (int) Math.floor( fractionalRow );
		// Clamp, then wrap. A grid that wraps in longitude reaches column columnCount, which the modulo turns into its
		// first column. Any other grid clamps its stencil at its last column, below columnCount, so the modulo leaves it.
		int column0 = columnStep0 % this.columnCount;
		int column1 = Math.min( columnStep0 + 1 , this.lastReachableColumn ) % this.columnCount;
		int row1 = Math.min( row0 + 1 , this.rowCount - 1 );
		double weightColumn = fractionalColumn - columnStep0;
		double weightRow = fractionalRow - row0;

		int indexRow0 = row0 * this.columnCount;
		int indexRow1 = row1 * this.columnCount;
		float topLeft = this.values[ indexRow0 + column0 ];
		float topRight = this.values[ indexRow0 + column1 ];
		float bottomLeft = this.values[ indexRow1 + column0 ];
		float bottomRight = this.values[ indexRow1 + column1 ];
		if(  Float.isNaN( topLeft )  ||  Float.isNaN( topRight )  ||  Float.isNaN( bottomLeft )  ||  Float.isNaN( bottomRight )  ) {
			return Double.NaN;
		}

		double top = topLeft + weightColumn * ( topRight - topLeft );
		double bottom = bottomLeft + weightColumn * ( bottomRight - bottomLeft );
		return top + weightRow * ( bottom - top );
	}


	/**
	 * Returns the number of rows (north-south) of the grid.
	 *
	 * @return	number of rows.
	 */
	public int rowCount()
	{
		return this.rowCount;
	}


	/**
	 * Returns the number of columns (west-east) of the grid.
	 *
	 * @return	number of columns.
	 */
	public int columnCount()
	{
		return this.columnCount;
	}


	/**
	 * Returns the cell size (grid spacing), the same in both directions.
	 *
	 * @return	cell size. [rad]
	 */
	public double cellSizeRadians()
	{
		return this.cellSize;
	}


	/**
	 * Returns the latitude of the cell centers of a grid row; row 0 is the northernmost.
	 *
	 * @param row	row index, in {@code [0, rowCount - 1]}.
	 * @return	latitude of the row's cell centers. [rad]
	 */
	public double latitudeOfRow( int row )
	{
		return this.northCenterLatitude - row * this.cellSize;
	}


	/**
	 * Returns the longitude of the cell centers of a grid column; column 0 is the westernmost.
	 *
	 * @param column	column index, in {@code [0, columnCount - 1]}.
	 * @return	longitude of the column's cell centers. [rad]
	 */
	public double longitudeOfColumn( int column )
	{
		return this.westCenterLongitude + column * this.cellSize;
	}


	/**
	 * Returns the stored value of a grid cell, without interpolation, or {@link Double#NaN} for a no-data cell.
	 *
	 * @param row		row index, in {@code [0, rowCount - 1]} (0 is the northernmost).
	 * @param column	column index, in {@code [0, columnCount - 1]} (0 is the westernmost).
	 * @return	cell value in the unit of the file, or {@code NaN} if the cell has no data.
	 */
	public double value( int row , int column )
	{
		return this.values[ row * this.columnCount + column ];
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE CONSTRUCTORS
	////////////////////////////////////////////////////////////////

	/**
	 * Constructs a grid from already-parsed values. All angular arguments are in radians.
	 *
	 * @param modelName					name of the grid.
	 * @param columnCount				number of columns (west-east).
	 * @param rowCount					number of rows (north-south).
	 * @param cellSizeRadians			cell spacing. [rad]
	 * @param westCenterLongitudeRadians	longitude of the westernmost column's cell centers. [rad]
	 * @param northCenterLatitudeRadians	latitude of the northernmost row's cell centers. [rad]
	 * @param values				values, row-major, north row first (no-data as {@link Float#NaN}), in the unit of the file.
	 */
	private GridGeophysicalModel( String modelName , int columnCount , int rowCount , double cellSizeRadians ,
			double westCenterLongitudeRadians , double northCenterLatitudeRadians , float[] values )
	{
		this.modelName = modelName;
		this.columnCount = columnCount;
		this.rowCount = rowCount;
		this.cellSize = cellSizeRadians;
		this.westCenterLongitude = westCenterLongitudeRadians;
		this.northCenterLatitude = northCenterLatitudeRadians;
		// A whole number of columns spans the circle within half a cell only when it spans it exactly.
		boolean isWrappedInLongitude = Math.abs( columnCount * cellSizeRadians - 2.0 * Math.PI ) < 0.5 * cellSizeRadians;
		this.lastReachableColumn = isWrappedInLongitude ? columnCount : columnCount - 1;
		this.values = values;
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE STATIC METHODS
	////////////////////////////////////////////////////////////////

	/**
	 * Returns the name of a file without its directory and its extension, which names the grid loaded from it.
	 *
	 * @param filePath	path to the file.
	 * @return	name of the file without its directory and its extension.
	 */
	private static String modelNameOf( String filePath )
	{
		String fileName = new File( filePath ).getName();
		int extensionStart = fileName.lastIndexOf( '.' );
		return ( extensionStart > 0 ) ? fileName.substring( 0 , extensionStart ) : fileName;
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE STATIC METHODS - ESRI ASCII GRID
	////////////////////////////////////////////////////////////////

	/**
	 * Parses an ESRI ASCII Grid from a reader into a grid.
	 *
	 * @param reader		reader positioned at the start of the ESRI ASCII Grid.
	 * @param modelName	name of the grid.
	 * @return	parsed grid.
	 * @throws IOException	if the content cannot be read or parsed.
	 */
	private static GridGeophysicalModel readAsciiGrid( BufferedReader reader , String modelName ) throws IOException
	{
		int columns = -1;
		int rows = -1;
		double cellSizeDegrees = Double.NaN;
		double anchorLongitude = Double.NaN;
		double anchorLatitude = Double.NaN;
		boolean anchorLongitudeIsCorner = false;
		boolean anchorLatitudeIsCorner = false;
		double noDataValue = Double.NaN;
		boolean hasNoDataValue = false;

		// Header: lines starting with a letter are key-value pairs; the first line starting with a number begins the data.
		String line;
		String firstDataLine = null;
		while( ( line = reader.readLine() ) != null ) {
			String trimmed = line.trim();
			if( trimmed.isEmpty() ) {
				continue;
			}
			if( !Character.isLetter( trimmed.charAt( 0 ) ) ) {
				firstDataLine = trimmed;
				break;
			}
			String[] keyValue = trimmed.split( "\\s+" , 2 );
			if( keyValue.length < 2 ) {
				throw new IOException( "Malformed ESRI ASCII Grid header line: " + trimmed );
			}
			String key = keyValue[0].toLowerCase();
			String value = keyValue[1].trim();
			switch( key ) {
				case "ncols":        columns = Integer.parseInt( value );  break;
				case "nrows":        rows = Integer.parseInt( value );  break;
				case "cellsize":     cellSizeDegrees = Double.parseDouble( value );  break;
				case "xllcorner":    anchorLongitude = Double.parseDouble( value );  anchorLongitudeIsCorner = true;  break;
				case "xllcenter":    anchorLongitude = Double.parseDouble( value );  anchorLongitudeIsCorner = false;  break;
				case "yllcorner":    anchorLatitude = Double.parseDouble( value );  anchorLatitudeIsCorner = true;  break;
				case "yllcenter":    anchorLatitude = Double.parseDouble( value );  anchorLatitudeIsCorner = false;  break;
				case "nodata_value": noDataValue = Double.parseDouble( value );  hasNoDataValue = true;  break;
				default:             throw new IOException( "Unknown ESRI ASCII Grid header key: " + keyValue[0] );
			}
		}

		if(  columns <= 0  ||  rows <= 0  ||  Double.isNaN( cellSizeDegrees )
				||  Double.isNaN( anchorLongitude )  ||  Double.isNaN( anchorLatitude )  ) {
			throw new IOException( "Incomplete ESRI ASCII Grid header (need ncols, nrows, cellsize, and a lower-left anchor)." );
		}

		float[] values = readAsciiValues( reader , firstDataLine , columns * rows , noDataValue , hasNoDataValue );

		// Reduce the lower-left anchor to cell centers, then locate the west column and the north row.
		double southWestCenterLongitude = anchorLongitudeIsCorner ? anchorLongitude + 0.5 * cellSizeDegrees : anchorLongitude;
		double southWestCenterLatitude = anchorLatitudeIsCorner ? anchorLatitude + 0.5 * cellSizeDegrees : anchorLatitude;
		double northCenterLatitudeDegrees = southWestCenterLatitude + ( rows - 1 ) * cellSizeDegrees;
		return new GridGeophysicalModel( modelName , columns , rows , Math.toRadians( cellSizeDegrees ) ,
				Math.toRadians( southWestCenterLongitude ) , Math.toRadians( northCenterLatitudeDegrees ) , values );
	}


	/**
	 * Reads the ASCII grid values, parsing the already-consumed first data line and then the rest of the reader, until
	 * the expected number of values has been collected. No-data values are stored as {@link Float#NaN}.
	 *
	 * @param reader			reader positioned just after the first data line.
	 * @param firstDataLine		the first data line, already read while detecting the end of the header.
	 * @param expectedCount		number of values expected ({@code ncols * nrows}).
	 * @param noDataValue		value that marks a missing cell.
	 * @param hasNoDataValue	whether a no-data value was declared in the header.
	 * @return	parsed values, row-major, north row first, in the unit of the file.
	 * @throws IOException	if the number of values does not match, or a value cannot be parsed.
	 */
	private static float[] readAsciiValues( BufferedReader reader , String firstDataLine , int expectedCount ,
			double noDataValue , boolean hasNoDataValue ) throws IOException
	{
		float[] values = new float[ expectedCount ];
		int count = 0;
		String line = firstDataLine;
		while( line != null ) {
			String trimmed = line.trim();
			if( !trimmed.isEmpty() ) {
				for( String token : trimmed.split( "\\s+" ) ) {
					if( count >= expectedCount ) {
						throw new IOException( "ESRI ASCII Grid has more values than ncols * nrows = " + expectedCount );
					}
					double parsed = Double.parseDouble( token );
					values[ count++ ] = ( hasNoDataValue  &&  parsed == noDataValue ) ? Float.NaN : (float) parsed;
				}
			}
			line = reader.readLine();
		}
		if( count != expectedCount ) {
			throw new IOException( "ESRI ASCII Grid has " + count + " values, expected ncols * nrows = " + expectedCount );
		}
		return values;
	}



	////////////////////////////////////////////////////////////////
	/// PRIVATE STATIC METHODS - GEOTIFF
	////////////////////////////////////////////////////////////////

	/**
	 * Parses a GeoTIFF from an image input stream into a grid, using the JDK's ImageIO TIFF reader. The stream is
	 * read fully and closed.
	 *
	 * @param input		image input stream over the GeoTIFF.
	 * @param modelName	name of the grid.
	 * @return	parsed grid.
	 * @throws IOException	if the content cannot be read or parsed.
	 */
	private static GridGeophysicalModel readGeoTiff( ImageInputStream input , String modelName ) throws IOException
	{
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName( "TIFF" );
		if( !readers.hasNext() ) {
			throw new IOException( "No TIFF ImageReader is available in this JDK." );
		}
		ImageReader reader = readers.next();
		try {
			reader.setInput( input , true );
			int width = reader.getWidth( 0 );
			int height = reader.getHeight( 0 );
			TIFFDirectory directory = TIFFDirectory.createFromMetadata( reader.getImageMetadata( 0 ) );

			double[] pixelScale = requiredDoubles( directory , TAG_MODEL_PIXEL_SCALE , "ModelPixelScale (33550)" );
			double[] tiepoint = requiredDoubles( directory , TAG_MODEL_TIEPOINT , "ModelTiepoint (33922)" );
			double pixelWidthDegrees = pixelScale[0];
			double pixelHeightDegrees = pixelScale[1];
			if( Math.abs( pixelWidthDegrees - pixelHeightDegrees ) > 1.0e-12 ) {
				throw new IOException( "Non-square GeoTIFF pixels are not supported: " + pixelWidthDegrees + " x " + pixelHeightDegrees );
			}

			// The tiepoint maps raster point ( i , j ) to geographic ( x , y ); locate the reference point of raster (0,0).
			double referenceColumn = tiepoint[0];
			double referenceRow = tiepoint[1];
			double referenceLongitude = tiepoint[3];
			double referenceLatitude = tiepoint[4];
			double column0ReferenceLongitude = referenceLongitude - referenceColumn * pixelWidthDegrees;
			double row0ReferenceLatitude = referenceLatitude + referenceRow * pixelHeightDegrees;

			// For a point-registered raster the tiepoint is the cell center (node); otherwise it is the cell corner.
			double nwCenterLongitudeDegrees;
			double nwCenterLatitudeDegrees;
			if( rasterTypeOf( directory ) == RASTER_PIXEL_IS_POINT ) {
				nwCenterLongitudeDegrees = column0ReferenceLongitude;
				nwCenterLatitudeDegrees = row0ReferenceLatitude;
			} else {
				nwCenterLongitudeDegrees = column0ReferenceLongitude + 0.5 * pixelWidthDegrees;
				nwCenterLatitudeDegrees = row0ReferenceLatitude - 0.5 * pixelHeightDegrees;
			}

			double noDataValue = Double.NaN;
			boolean hasNoDataValue = false;
			TIFFField noDataField = directory.getTIFFField( TAG_GDAL_NODATA );
			if( noDataField != null ) {
				try {
					noDataValue = Double.parseDouble( noDataField.getValueAsString( 0 ).trim() );
					hasNoDataValue = true;
				} catch( NumberFormatException ignored ) {
					// Leave hasNoDataValue false if the tag is not a parsable number.
				}
			}

			// The JDK TIFF reader does not support readRaster for these images, but read(0) preserves the float samples.
			Raster raster = reader.read( 0 ).getRaster();
			float[] values = new float[ width * height ];
			for( int row = 0; row < height; row++ ) {
				int rowBase = row * width;
				for( int column = 0; column < width; column++ ) {
					double value = raster.getSampleDouble( column , row , 0 );
					boolean missing = Double.isNaN( value )  ||  ( hasNoDataValue  &&  value == noDataValue );
					values[ rowBase + column ] = missing ? Float.NaN : (float) value;
				}
			}

			return new GridGeophysicalModel( modelName , width , height , Math.toRadians( pixelWidthDegrees ) ,
					Math.toRadians( nwCenterLongitudeDegrees ) , Math.toRadians( nwCenterLatitudeDegrees ) , values );
		} finally {
			reader.dispose();
			input.close();
		}
	}


	/**
	 * Returns a required GeoTIFF tag as a {@code double} array.
	 *
	 * @param directory	the TIFF directory.
	 * @param tag		tag number.
	 * @param name		human-readable tag name, for the error message.
	 * @return	the tag values.
	 * @throws IOException	if the tag is absent.
	 */
	private static double[] requiredDoubles( TIFFDirectory directory , int tag , String name ) throws IOException
	{
		TIFFField field = directory.getTIFFField( tag );
		if( field == null ) {
			throw new IOException( "GeoTIFF is missing the " + name + " tag." );
		}
		double[] values = new double[ field.getCount() ];
		for( int i = 0; i < values.length; i++ ) {
			values[i] = field.getAsDouble( i );
		}
		return values;
	}


	/**
	 * Returns the {@code GTRasterTypeGeoKey} value (1 = area, 2 = point) from the GeoKeyDirectory, defaulting to area.
	 *
	 * @param directory	the TIFF directory.
	 * @return	the raster type code (defaults to 1, area, when absent).
	 */
	private static int rasterTypeOf( TIFFDirectory directory )
	{
		TIFFField field = directory.getTIFFField( TAG_GEO_KEY_DIRECTORY );
		if( field == null ) {
			return 1;
		}
		// The directory is a header of 4 shorts, then key entries of 4 shorts: { keyId, tagLocation, count, value }.
		int count = field.getCount();
		for( int i = 4; i + 3 < count; i += 4 ) {
			int keyId = field.getAsInt( i );
			int tagLocation = field.getAsInt( i + 1 );
			int value = field.getAsInt( i + 3 );
			if( keyId == GEO_KEY_RASTER_TYPE  &&  tagLocation == 0 ) {
				return value;
			}
		}
		return 1;
	}

}
