# gru-module-workflow-appointment
Module that links appointments to workflows

## Tasks that do nothing

These cases do not stop the action:

* The change of status of an appointment, when the new status is not configured: the appointment is not changed, a WARN gives the id of the task.
* The notification of an appointment without address: nobody is notified, a DEBUG line gives the id of the appointment.

## Tasks that change an appointment

The tasks that set the actions to cancel and report an appointment, the notification of the user (action to cancel) and the choice of the administrator only write their own values. An appointment that is cancelled while the action runs stays cancelled, and its places stay free. These values are also written on an appointment that is already cancelled, as it can be validated again.

## Links to cancel or validate an appointment

The links `url_cancel` and `url_validate` sent to an administrator lead to a page of the front office, even when the action is done in the back office. They use `lutece.prod.url`: set it on a site whose back office and front office have different URLs. Without it, they use the URL of the request.

That page checks the link, then opens the page of the action in the back office (`lutece.admin.prod.url`). An administrator who is not signed in signs in first. The rights are those of the administrator who is signed in, and the action asks for a confirmation.

A link is valid for 3 days. Change it with `workflow-appointment.executeWorkflowAction.links_limit_validity` (number of days). With 0, the links have no end of validity: do not use it on a real site. A refused link writes a line in the security log, with the reason `expired_link` or `invalid_link`.
