/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.plugins.workflow.modules.appointment.web;

import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Calendar;
import java.util.Locale;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Named;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.appointment.web.AppointmentJspBean;
import fr.paris.lutece.plugins.workflow.modules.appointment.service.WorkflowAppointmentPlugin;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.message.SiteMessage;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.message.SiteMessageService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.portal.service.util.CryptoService;
import fr.paris.lutece.util.url.UrlItem;

/**
 * Do execute a workflow action
 */
@ApplicationScoped
@Named
public class ExecuteWorkflowAction
{
    private static final Logger LOGGER = LogManager.getLogger( );
    // Parameters
    private static final String PARAMETER_ID_ACTION = "id_action";
    private static final String PARAMETER_ID_ADMIN_USER = "id_admin_user";
    private static final String PARAMETER_ID_RESOURCE = "id_resource";
    private static final String PARAMETER_TIMESTAMP = "timestamp";
    private static final String PARAMETER_KEY = "key";

    // Properties
    private static final String PROPERTY_LINKS_LIMIT_VALIDITY = "workflow-appointment.executeWorkflowAction.links_limit_validity";

    // JSP URL
    private static final String JSP_URL_EXECUTE_WORKFLOW_ACTION = "jsp/site/plugins/workflow/modules/appointment/DoExecuteWorkflowAction.jsp";

    // Error
    private static final String ERROR_MESSAGE_ACCESS_DENIED = "portal.site.message.pageAccessDenied";
    private static final String REASON_INVALID_LINK = "invalid_link";

    // Constants
    private static final String KEY_SEPARATOR = ":";
    private static final int DEFAULT_LIMIT_TIME_VALIDITY = 3;

    /**
     * Do check if the given key is valid. If it is valid, then the user is redirected to the back office page that executes the workflow action. That page
     * asks the administrator to sign in if needed, checks the rights of the administrator who is signed in, and asks for a confirmation.
     * 
     * @param request
     *            The request
     * @param response
     *            The response
     * @return The next URL to redirect to
     * @throws SiteMessageException
     *             If a site message needs to be displayed
     */
    public String doExecuteWorkflowAction( HttpServletRequest request, HttpServletResponse response )
    {
        try
        {
            return doExecuteWorkflowActionInternal( request, response );
        }
        catch( SiteMessageException e )
        {
            return AppPathService.getSiteMessageUrl( request );
        }
    }

    private String doExecuteWorkflowActionInternal( HttpServletRequest request, HttpServletResponse response ) throws SiteMessageException
    {
        String strIdAction = request.getParameter( PARAMETER_ID_ACTION );
        String strIdAdminUser = request.getParameter( PARAMETER_ID_ADMIN_USER );
        String strIdResource = request.getParameter( PARAMETER_ID_RESOURCE );
        String strTimestamp = request.getParameter( PARAMETER_TIMESTAMP );
        String strKey = request.getParameter( PARAMETER_KEY );

        if ( StringUtils.isNotEmpty( strIdAction ) && StringUtils.isNumeric( strIdAction ) && StringUtils.isNotEmpty( strTimestamp )
                && StringUtils.isNumeric( strTimestamp ) && StringUtils.isNotEmpty( strIdResource ) && StringUtils.isNumeric( strIdResource )
                && StringUtils.isNotEmpty( strKey ) && StringUtils.isNotEmpty( strIdAdminUser ) && StringUtils.isNumeric( strIdAdminUser ) )
        {
            int nIdAction;
            int nIdAdminUser;
            int nIdResource;
            long lTimestamp;

            try
            {
                nIdAction = Integer.parseInt( strIdAction );
                nIdAdminUser = Integer.parseInt( strIdAdminUser );
                nIdResource = Integer.parseInt( strIdResource );
                lTimestamp = Long.parseLong( strTimestamp );
            }
            catch( NumberFormatException e )
            {
                // more digits than an identifier has
                return refuse( request, REASON_INVALID_LINK, null );
            }

            String strTarget = "appointment:" + nIdResource + ",action:" + nIdAction;
            int nLinkLimitValidity = AppPropertiesService.getPropertyInt( PROPERTY_LINKS_LIMIT_VALIDITY, DEFAULT_LIMIT_TIME_VALIDITY );

            if ( nLinkLimitValidity > 0 )
            {
                Calendar calendar = Calendar.getInstance( WorkflowAppointmentPlugin.getPluginLocale( Locale.getDefault( ) ) );
                calendar.add( Calendar.DAY_OF_WEEK, -1 * nLinkLimitValidity );

                if ( calendar.getTimeInMillis( ) > lTimestamp )
                {
                    return refuse( request, SecurityRefusalLog.REASON_EXPIRED_LINK, strTarget );
                }
            }

            String strComputedKey = computeAuthenticationKey( nIdAction, nIdAdminUser, lTimestamp, nIdResource );

            if ( !isSameKey( strComputedKey, strKey ) || nIdAdminUser <= 0 || AdminUserHome.findByPrimaryKey( nIdAdminUser ) == null )
            {
                return refuse( request, REASON_INVALID_LINK, strTarget );
            }

            LOGGER.info( "Link to the action {} of the appointment {}, sent to the administrator {}: accepted", nIdAction, nIdResource, nIdAdminUser );

            return AppointmentJspBean.getUrlExecuteWorkflowAction( request, strIdResource, strIdAction );
        }

        return refuse( request, REASON_INVALID_LINK, null );
    }

    /**
     * Refuse a link: write it in the security log and show the access denied message
     *
     * @param request
     *            The request
     * @param strReason
     *            The reason of the refusal
     * @param strTarget
     *            The appointment and the action of the link, null if they cannot be read
     * @return null, never reached: the message is an exception
     * @throws SiteMessageException
     *             The message to display
     */
    private static String refuse( HttpServletRequest request, String strReason, String strTarget ) throws SiteMessageException
    {
        SecurityRefusalLog.log( SecurityRefusalLog.EVENT_ACCESS_DENIED, strReason, null, request, strTarget );
        SiteMessageService.setMessage( request, ERROR_MESSAGE_ACCESS_DENIED, SiteMessage.TYPE_ERROR );

        return null;
    }

    /**
     * Get the URL to execute a workflow action on an appointment
     * 
     * @param strBaseURL
     *            The base URL to use
     * @param nIdWorkflowAction
     *            The id of the workflow action to execute
     * @param nIdAdminUser
     *            The id of the administrator the link is sent to
     * @param nIdResource
     *            The id of the appointment to execute the workflow action on
     * @return The URL
     */
    public static String getExecuteWorkflowActionUrl( String strBaseURL, int nIdWorkflowAction, int nIdAdminUser, int nIdResource )
    {
        long lTimestamp = System.currentTimeMillis( );
        UrlItem urlItem = new UrlItem( strBaseURL + JSP_URL_EXECUTE_WORKFLOW_ACTION );
        urlItem.addParameter( PARAMETER_ID_ACTION, nIdWorkflowAction );
        urlItem.addParameter( PARAMETER_ID_RESOURCE, nIdResource );
        urlItem.addParameter( PARAMETER_ID_ADMIN_USER, nIdAdminUser );
        urlItem.addParameter( PARAMETER_TIMESTAMP, Long.toString( lTimestamp ) );
        urlItem.addParameter( PARAMETER_KEY, computeAuthenticationKey( nIdWorkflowAction, nIdAdminUser, lTimestamp, nIdResource ) );

        return urlItem.getUrl( );
    }

    /**
     * Compute the authentication key to execute a workflow action
     * 
     * @param nIdAction
     *            The id of the action to execute
     * @param nIdAdminUser
     *            The id of the administrator the link is sent to
     * @param nTimestamp
     *            The timestamp used when the link was created
     * @param nIdResource
     *            The id of the workflow resource
     * @return The HMAC-SHA256, keyed with the application crypto key, of the four values joined with a separator: each
     *         value is signed on its own, so no other combination of values carries the same key
     */
    static String computeAuthenticationKey( int nIdAction, int nIdAdminUser, long nTimestamp, int nIdResource )
    {
        return CryptoService.hmacSHA256( String.join( KEY_SEPARATOR, String.valueOf( nIdAction ), String.valueOf( nIdAdminUser ),
                String.valueOf( nTimestamp ), String.valueOf( nIdResource ) ) );
    }

    /**
     * Compare a key received in a link with the computed one, in a time that does not depend on the first difference
     *
     * @param strComputedKey
     *            The key computed from the link values
     * @param strKey
     *            The key the link carries
     * @return true when both keys are equal
     */
    private static boolean isSameKey( String strComputedKey, String strKey )
    {
        return strComputedKey != null && strKey != null
                && MessageDigest.isEqual( strComputedKey.getBytes( StandardCharsets.UTF_8 ), strKey.getBytes( StandardCharsets.UTF_8 ) );
    }
}
