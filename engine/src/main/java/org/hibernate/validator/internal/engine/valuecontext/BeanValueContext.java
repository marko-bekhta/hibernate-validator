package org.hibernate.validator.internal.engine.valuecontext;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import org.hibernate.validator.internal.engine.path.MutablePath;
import org.hibernate.validator.internal.metadata.aggregated.BeanMetaData;
import org.hibernate.validator.internal.metadata.core.MetaConstraint;
import org.hibernate.validator.internal.util.ExecutableParameterNameProvider;
import org.hibernate.validator.internal.util.stereotypes.Lazy;

/**
 * @author Marko Bekhta
 */
public final class BeanValueContext<T, V> extends ValueContext<T, V> {

	// Most beans are validated for a single group. Allocate a set only for additional groups.
	private Class<?> firstProcessedGroup;
	@Lazy
	private Set<Class<?>> additionalProcessedGroups;

	/**
	 * To track when the constraint is in multiple groups, and it was already processed for some other group.
	 */
	@Lazy
	private Map<MetaConstraint<?>, Boolean> alreadyProcessedMetaConstraints;

	BeanValueContext(ValueContext<?, ?> parentContext, ExecutableParameterNameProvider parameterNameProvider, T currentBean, BeanMetaData<T> currentBeanMetaData, MutablePath propertyPath) {
		super( parentContext, parameterNameProvider, currentBean, currentBeanMetaData, propertyPath );
	}

	@SuppressWarnings("unchecked")
	public BeanMetaData<T> getCurrentBeanMetaData() {
		return (BeanMetaData<T>) currentValidatable;
	}

	public void reset(Object currentBean, MutablePath propertyPath, BeanMetaData<?> currentBeanMetaData) {
		this.currentValidatable = currentBeanMetaData;
		this.currentBean = currentBean;
		this.propertyPath = propertyPath;
		this.firstProcessedGroup = null;
		this.additionalProcessedGroups = null;
		this.alreadyProcessedMetaConstraints = null;
		this.currentGroup = null;
	}

	@Override
	public boolean isBeanAlreadyValidated(Object value, Class<?> group) {
		ValueContext<?, ?> curr = this;
		while ( curr != null ) {
			if ( curr.currentBean == value ) {
				return curr.isProcessedForGroup( group );
			}
			curr = curr.parentContext;
		}
		return false;
	}

	@Override
	public void markCurrentGroupAsProcessed() {
		if ( firstProcessedGroup == null ) {
			firstProcessedGroup = currentGroup;
		}
		else if ( currentGroup != firstProcessedGroup ) {
			if ( additionalProcessedGroups == null ) {
				additionalProcessedGroups = new HashSet<>();
			}
			additionalProcessedGroups.add( currentGroup );
		}
	}

	@Override
	protected boolean isProcessedForGroup(Class<?> group) {
		// An active container cascade can be on the path even when it has no bean constraints to process.
		return group == currentGroup
				|| group == firstProcessedGroup
				|| ( additionalProcessedGroups != null && additionalProcessedGroups.contains( group ) );
	}

	@Override
	public void markConstraintProcessed(MetaConstraint<?> metaConstraint) {
		if ( alreadyProcessedMetaConstraints == null ) {
			alreadyProcessedMetaConstraints = new IdentityHashMap<>();
		}
		alreadyProcessedMetaConstraints.put( metaConstraint, Boolean.TRUE );
	}

	@Override
	public boolean hasMetaConstraintBeenProcessed(MetaConstraint<?> metaConstraint) {
		return alreadyProcessedMetaConstraints != null && alreadyProcessedMetaConstraints.containsKey( metaConstraint );
	}
}
