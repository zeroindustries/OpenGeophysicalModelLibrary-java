package geophysicalModelLibrary.magnetic;


import geophysicalModelLibrary.GeophysicalModel;
import numericalLibrary.types.Vector3;



/**
 * Represents a magnetic field model.
 */
public interface MagneticFieldModel
	extends GeophysicalModel
{
    ////////////////////////////////////////////////////////////////
    /// PUBLIC ABSTRACT METHODS
    ////////////////////////////////////////////////////////////////
    
	/**
	 * Sets the position at which the {@link MagneticFieldModel} will be evaluated.
	 * 
	 * @param position	position at which the {@link MagneticFieldModel} will be evaluated.
	 * 
	 * @see #acceleration()
	 */
	public void setPosition( Vector3 position );
	
	
	/**
	 * Returns the magnetic field at the resulting from evaluating the {@link MagneticFieldModel} at the position set through {@link #setPosition(Vector3)},
	 * 
	 * @return	magnetic field vector resulting from evaluating the {@link MagneticFieldModel} at the established position. [T]
	 * 
	 * @see #setPosition(Vector3)
	 */
    public Vector3 getMagneticField();

}
