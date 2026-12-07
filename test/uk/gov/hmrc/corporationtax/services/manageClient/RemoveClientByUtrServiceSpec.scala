package uk.gov.hmrc.corporationtax.services.manageClient

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{times, verify, when}
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import org.scalatestplus.mockito.MockitoSugar
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.models.manageClient.RemoveClientStatus
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrServiceSpec extends AnyWordSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait BaseSetup {
    implicit val hc: HeaderCarrier = HeaderCarrier()

    private val cc: ControllerComponents = stubControllerComponents()
    implicit val ec: ExecutionContext    = cc.executionContext

    val service = new RemoveClientStatus()

    val irAgentReference = "SN003"
    val credentialId     = "637763"
    val utr              = "HX7373"
  }

  "RemoveClientByUtrService.removeClientByUtr" should {

    "remove client successfully" in new BaseSetup {

      when(mockRds.getClientByUtr(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(allClients))

      val result: RemoveClientStatus = service.removeClientByUtr(irAgentReference, credentialId, utr).futureValue

      result shouldBe allClients

    }
    "propagate any errors or exceptions from connector" in new BaseSetup {

      val ex: RuntimeException = intercept[RuntimeException] {
        service.removeClientByUtr(irAgentReference, credentialId, utr).futureValue
      }

      ex.getMessage should include("boom")
    }
  }
}
