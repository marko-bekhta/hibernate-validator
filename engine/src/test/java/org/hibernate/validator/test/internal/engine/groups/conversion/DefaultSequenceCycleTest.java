/*
 * SPDX-License-Identifier: Apache-2.0
 * Copyright Red Hat Inc. and Hibernate Authors
 */
package org.hibernate.validator.test.internal.engine.groups.conversion;

import static org.hibernate.validator.testutils.ValidatorUtil.getValidator;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.GroupSequence;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.ConvertGroup;
import jakarta.validation.groups.Default;

import org.junit.jupiter.api.Test;

public class DefaultSequenceCycleTest {
	interface First {
	}

	interface Second {
	}

	interface Both extends First, Second {
	}

	interface Other {
	}

	@GroupSequence({ Both.class, Node.class })
	static class Node {
		@NotNull(groups = { Both.class, First.class, Second.class })
		String name;

		@NotNull(groups = Other.class)
		String otherName = "valid";

		@Valid
		Links links;
	}

	static class Links {
		@Valid
		@ConvertGroup(to = Other.class)
		Node toOther;

		@Valid
		@ConvertGroup(from = Other.class, to = Default.class)
		Node toDefault;

		@Valid
		@ConvertGroup(from = Other.class, to = First.class)
		Node toFirst;

		@Valid
		@ConvertGroup(from = Other.class, to = Second.class)
		Node toSecond;

		@Valid
		@ConvertGroup(from = Other.class, to = Both.class)
		Node toBoth;
	}

	@Test
	public void convertedBackEdgesRecognizeTheRequestedGroupAndTheInheritedMembers() {
		Node root = new Node();
		root.links = new Links();
		root.links.toDefault = root;
		root.links.toFirst = root;
		root.links.toSecond = root;
		root.links.toBoth = root;

		assertEquals( Set.of( "name" ), paths( root, Default.class, Other.class ) );
		assertEquals( Set.of( "name" ), paths( root, Other.class, Default.class ) );

		root.links.toDefault = new Node();
		assertEquals( Set.of( "name", "links.toDefault.name" ), paths( root, Default.class, Other.class ) );
	}

	@Test
	public void localDefaultSequenceRetainsAPreviouslyProcessedOrdinaryGroup() {
		Node root = new Node();
		root.otherName = null;
		root.links = new Links();
		root.links.toOther = root;

		assertEquals( Set.of( "otherName", "name" ), paths( root, Other.class, Default.class ) );
	}

	@GroupSequence({ First.class, Second.class })
	interface Ordered {
	}

	@GroupSequence({ Base.class, First.class })
	static class Base {
		@NotNull(groups = First.class)
		String baseName = "valid";
	}

	static class Sub extends Base {
		@NotNull(groups = First.class)
		String name;

		@NotNull(groups = Second.class)
		String late;

		@Valid
		@ConvertGroup(to = Ordered.class)
		Sub back;

		@Valid
		@ConvertGroup(to = First.class)
		Sub first;

		@Valid
		Via via;
	}

	static class Via {
		@Valid
		@ConvertGroup(to = Ordered.class)
		Sub back;
	}

	@Test
	public void aSuperclassLocalGroupLeavesSubclassConstraintsForTheConvertedSequence() {
		Sub root = new Sub();
		root.back = root;
		root.via = new Via();
		root.via.back = root;
		assertEquals( Set.of( "back.name", "via.back.name" ), paths( root ) );
	}

	@Test
	public void aSuperclassLocalGroupLeavesSubclassConstraintsForDirectConversion() {
		Sub root = new Sub();
		root.first = root;
		assertEquals( Set.of( "first.name" ), paths( root ) );
	}

	private static Set<String> paths(Object bean, Class<?>... groups) {
		return getValidator().validate( bean, groups ).stream()
				.map( ConstraintViolation::getPropertyPath ).map( Object::toString ).collect( Collectors.toSet() );
	}
}
