/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.appointment.service.archiver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.appointment.business.appointment.Appointment;
import fr.paris.lutece.plugins.workflow.modules.archive.ArchivalType;
import fr.paris.lutece.plugins.workflow.modules.archive.service.IArchiveProcessingService;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceWorkflow;

/**
 * The archive task calls every archiver for each archived resource: the appointment archiver only handles appointments
 */
public class WorkflowAppointmentResourceArchiverTest
{
    @Test
    public void testOtherResourceTypeIsIgnored( ) throws ReflectiveOperationException
    {
        List<String> calls = new ArrayList<>( );
        WorkflowAppointmentResourceArchiver archiver = createArchiver( calls );

        for ( ArchivalType type : ArchivalType.values( ) )
        {
            archiver.archiveResource( type, resource( "FORMS_FORM_RESPONSE" ) );
            archiver.archiveResource( type, resource( null ) );
        }
        archiver.archiveResource( ArchivalType.DELETE, null );

        assertEquals( List.of( ), calls );
    }

    @Test
    public void testAppointmentIsArchived( ) throws ReflectiveOperationException
    {
        List<String> calls = new ArrayList<>( );
        WorkflowAppointmentResourceArchiver archiver = createArchiver( calls );

        archiver.archiveResource( ArchivalType.DELETE, resource( Appointment.APPOINTMENT_RESOURCE_TYPE ) );
        archiver.archiveResource( ArchivalType.ANONYMIZE, resource( Appointment.APPOINTMENT_RESOURCE_TYPE ) );

        assertEquals( List.of( "delete:12", "anonymize:12" ), calls );
    }

    private static ResourceWorkflow resource( String strResourceType )
    {
        ResourceWorkflow resourceWorkflow = new ResourceWorkflow( );
        resourceWorkflow.setIdResource( 12 );
        resourceWorkflow.setResourceType( strResourceType );
        return resourceWorkflow;
    }

    private static WorkflowAppointmentResourceArchiver createArchiver( List<String> calls ) throws ReflectiveOperationException
    {
        WorkflowAppointmentResourceArchiver archiver = new WorkflowAppointmentResourceArchiver( );
        setField( archiver, "_deleteArchiveProcessingService", r -> calls.add( "delete:" + r.getIdResource( ) ) );
        setField( archiver, "_anonymizeArchiveProcessingService", r -> calls.add( "anonymize:" + r.getIdResource( ) ) );
        return archiver;
    }

    private static void setField( Object bean, String strName, IArchiveProcessingService service ) throws ReflectiveOperationException
    {
        Field field = WorkflowAppointmentResourceArchiver.class.getDeclaredField( strName );
        field.setAccessible( true );
        field.set( bean, service );
    }

    /**
     * Only the anonymization of an appointment is checked before the archiving
     */
    @Test
    public void testCanArchive( ) throws ReflectiveOperationException
    {
        WorkflowAppointmentResourceArchiver archiver = createArchiver( new ArrayList<>( ) );
        setField( archiver, "_anonymizeArchiveProcessingService", new IArchiveProcessingService( )
        {
            @Override
            public void archiveResource( ResourceWorkflow resourceWorkflow )
            {
                // not called
            }

            @Override
            public boolean canArchive( ResourceWorkflow resourceWorkflow )
            {
                return false;
            }
        } );

        assertFalse( archiver.canArchive( ArchivalType.ANONYMIZE, resource( Appointment.APPOINTMENT_RESOURCE_TYPE ) ) );
        assertTrue( archiver.canArchive( ArchivalType.DELETE, resource( Appointment.APPOINTMENT_RESOURCE_TYPE ) ) );
        assertTrue( archiver.canArchive( ArchivalType.ANONYMIZE, resource( "FORMS_FORM_RESPONSE" ) ) );
    }
}
