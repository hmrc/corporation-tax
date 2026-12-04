package uk.gov.hmrc.corporationtax.services.manageClient

import play.api.Logging
import uk.gov.hmrc.corporationtax.models.manageClient.{
  EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, RemoveClientStatus
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueMessageHeaderService
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrService @Inject(
  getClientByUtrService: GetClientsByUtrService,
  hasClientService: HasClientService,
  enqueueMessageHeaderService: EnqueueMessageHeaderService
)()(implicit ec: ExecutionContext)
    extends Logging {

  def removeClientByUtr(irAgentReference: String, credentialId: String, utr: String)(implicit
    hc: HeaderCarrier
  ): Future[RemoveClientStatus] = {
    logger.info(
      s"Calling GetClientByUtrRdsProxyConnector to retrieve AllClients: utr:$utr"
    )
    for {
      clientDetails <- getClientByUtrService.getClientByUtr(irAgentReference, credentialId, utr)
      hasClient     <- hasClientService.hasClient(utr.toLong, irAgentReference, credentialId)
    } yield
      if (clientDetails.clientCount == 1 && hasClient.status) {
        logger.info(s"Sent request to Enqueue Message to remove client: utr:$utr")

        val enqueueMessageHeaderRequest: EnqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
          sender = "Portal",
          queue = "AGTAUTH",
          replyQueue = "",
          correlationId = "",
          filter = "RemoveClient"
        )

        val enqueueMessageHeaderResponse: EnqueueMessageHeaderResponse = enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest)

        if (enqueueMessageHeaderResponse.messageID < 0) {
          logger.error(s"Failed to remove client. messageId was less than 0. urt: $utr")
          RemoveClientStatus(false, "Failed to remove client. messageId was less than 0. utr: $utr")
        } else {
          RemoveClientStatus(true, "Removed Client")
        }
      } else {
        logger.info(s"Sent request to Enqueue CLOB to remove client: utr:$utr")
        RemoveClientStatus(false, "Error: Failed criteria to remove client")
      }
  }

}
