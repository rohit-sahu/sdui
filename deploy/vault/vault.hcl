# Vault server configuration (single node, integrated Raft storage). Unverified until it has been run once.
# tls_disable is acceptable only on the private compose network. For anything else terminate TLS here or in front of Vault.
ui            = false
disable_mlock = true

storage "raft" {
  path    = "/vault/data"
  node_id = "vault-1"
}

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_disable     = true
}

api_addr     = "http://vault:8200"
cluster_addr = "http://vault:8201"
