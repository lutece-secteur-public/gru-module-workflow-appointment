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
package fr.paris.lutece.plugins.workflow.modules.appointment.service;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import fr.paris.lutece.plugins.appointment.business.appointment.Appointment;
import fr.paris.lutece.plugins.appointment.business.appointment.AppointmentDAO;
import fr.paris.lutece.plugins.appointment.business.appointment.AppointmentHome;
import fr.paris.lutece.plugins.appointment.business.appointment.AppointmentSlot;
import fr.paris.lutece.plugins.appointment.business.form.Form;
import fr.paris.lutece.plugins.appointment.business.form.FormHome;
import fr.paris.lutece.plugins.appointment.business.slot.Slot;
import fr.paris.lutece.plugins.appointment.business.slot.SlotHome;
import fr.paris.lutece.plugins.appointment.business.user.User;
import fr.paris.lutece.plugins.appointment.business.user.UserHome;
import fr.paris.lutece.plugins.appointment.service.AppointmentService;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.test.LuteceTestCase;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Alternative;

/**
 * An appointment cancelled, or reminded, by somebody else while a task runs: the task reads the values from before, as in a transaction that
 * began earlier (REPEATABLE READ)
 */
public abstract class AbstractAppointmentChangedMeanwhileTest extends LuteceTestCase
{
    protected static final int RANK = 2;

    protected int _nIdForm;
    protected int _nIdAppointment;
    private int _nIdUser;
    private int _nIdSlot;

    /**
     * The appointments: the readings of a transaction that began before the cancellation and the reminder
     */
    @Alternative
    @Priority( 100 )
    @ApplicationScoped
    public static class FormerReadings extends AppointmentDAO
    {
        private static volatile boolean _bActive;

        @Override
        public Appointment select( int nIdAppointment, Plugin plugin )
        {
            Appointment appointment = super.select( nIdAppointment, plugin );
            if ( _bActive && appointment != null )
            {
                appointment.setIsCancelled( false );
                appointment.setNotification( 0 );
            }
            return appointment;
        }
    }

    @BeforeEach
    public void createAppointment( )
    {
        FormerReadings._bActive = false;
        Form form = new Form( );
        form.setTitle( "meanwhile" );
        form.setDescription( "meanwhile" );
        form.setIsActive( true );
        _nIdForm = FormHome.create( form ).getIdForm( );
        User user = new User( );
        user.setFirstName( "Jean" );
        user.setLastName( "Dupont" );
        user.setEmail( "meanwhile@example.org" );
        _nIdUser = UserHome.create( user ).getIdUser( );
        LocalDateTime start = LocalDateTime.now( ).plusDays( 1 ).truncatedTo( ChronoUnit.SECONDS );
        Slot slot = new Slot( );
        slot.setIdForm( _nIdForm );
        slot.setStartingDateTime( start );
        slot.setEndingDateTime( start.plusMinutes( 30 ) );
        slot.setMaxCapacity( 3 );
        slot.setNbRemainingPlaces( 2 );
        slot.setNbPotentialRemainingPlaces( 2 );
        slot.setNbPlacestaken( 1 );
        slot.setIsOpen( true );
        slot.setIsSpecific( true );
        _nIdSlot = SlotHome.create( slot ).getIdSlot( );

        AppointmentSlot appointmentSlot = new AppointmentSlot( );
        appointmentSlot.setIdSlot( _nIdSlot );
        appointmentSlot.setNbPlaces( 1 );
        Appointment appointment = new Appointment( );
        appointment.setReference( "meanwhile-test" );
        appointment.setNbPlaces( 1 );
        appointment.setIdActionCancelled( 11 );
        appointment.setIdActionReported( 12 );
        appointment.setIdUser( _nIdUser );
        appointment.setListAppointmentSlot( new ArrayList<>( List.of( appointmentSlot ) ) );
        _nIdAppointment = AppointmentHome.create( appointment ).getIdAppointment( );
    }

    @AfterEach
    public void removeAppointment( )
    {
        FormerReadings._bActive = false;
        AppointmentHome.delete( _nIdAppointment );
        UserHome.delete( _nIdUser );
        SlotHome.delete( _nIdSlot );
        FormHome.delete( _nIdForm );
    }

    /**
     * Runs a task on an appointment that is cancelled once the task has read it
     */
    protected void runWhileCancelled( Runnable task )
    {
        Appointment cancelled = stored( );
        cancelled.setIsCancelled( true );
        AppointmentService.updateAppointment( cancelled );
        runWithFormerReadings( task );

        assertTrue( stored( ).getIsCancelled( ), "still cancelled" );
        Slot slot = SlotHome.findByPrimaryKey( _nIdSlot );
        assertEquals( 3, slot.getNbRemainingPlaces( ), "the place given back stays free" );
        assertEquals( 0, slot.getNbPlacesTaken( ) );
    }

    /**
     * Runs a task on an appointment whose reminder is recorded once the task has read it
     */
    protected void runWhileReminded( Runnable task )
    {
        Appointment reminded = stored( );
        reminded.setNotification( RANK );
        AppointmentHome.update( reminded );
        runWithFormerReadings( task );

        assertEquals( RANK, stored( ).getNotification( ), "the reminder stays recorded" );
        assertFalse( stored( ).getIsCancelled( ) );
    }

    private static void runWithFormerReadings( Runnable task )
    {
        FormerReadings._bActive = true;
        try
        {
            task.run( );
        }
        finally
        {
            FormerReadings._bActive = false;
        }
    }

    protected Appointment stored( )
    {
        return AppointmentService.findAppointmentById( _nIdAppointment );
    }

    protected ResourceHistory history( int nIdHistory )
    {
        ResourceHistory history = new ResourceHistory( );
        history.setId( nIdHistory );
        history.setIdResource( _nIdAppointment );
        history.setResourceType( Appointment.APPOINTMENT_RESOURCE_TYPE );
        return history;
    }

    /**
     * Gives to a task a service that always finds the same object
     */
    protected static void setService( Class<?> taskClass, Object task, String strField, Object found )
    {
        try
        {
            Field field = taskClass.getDeclaredField( strField );
            field.setAccessible( true );
            field.set( task, Proxy.newProxyInstance( taskClass.getClassLoader( ), new Class<?> [ ] {
                    field.getType( )
            }, ( proxy, method, args ) -> "findByPrimaryKey".equals( method.getName( ) ) ? found : null ) );
        }
        catch( ReflectiveOperationException e )
        {
            throw new IllegalStateException( e );
        }
    }
}
