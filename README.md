
# corporation-tax

This is a placeholder README.md for a new repository

Service Manager: `sm2 --start DASS_CTCORE_ALL`

To run all tests and coverage: `sbt scalafmtAll clean compile coverage test it/test coverageOff coverageReport`

In local and staging the service will be routing to [corporation-tax-stubs]("https://github.com/hmrc/corporation-tax-stubs"):

To run the service against [rds-datacache-proxy]("https://github.com/hmrc/rds-datacache-proxy/")
- run service with: `sbt "run -Dmicroservice.services.rds-datacache-proxy.port=6992 -Dmicroservice.services.rds-datacache-proxy.path=/rds-datacache-proxy"`

- To run the service against [client-exchange-proxy]("https://github.com/hmrc/client-exchange-proxy/")
run service with: `sbt "run -Dmicroservice.services.client-exchange-proxy.port=9101 -Dmicroservice.services.client-exchange-proxy.path=/client-exchange-proxy"`

- To run service against [client-exchange-proxy]("https://github.com/hmrc/client-exchange-proxy/") and [rds-datacache-proxy]("https://github.com/hmrc/rds-datacache-proxy/") together
- run service with: `sbt "run -Dmicroservice.services.rds-datacache-proxy.port=6992 -Dmicroservice.services.rds-datacache-proxy.path=/rds-datacache-proxy -Dmicroservice.services.client-exchange-proxy.port=9101 -Dmicroservice.services.client-exchange-proxy.path=/client-exchange-proxy"`

### License
This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").