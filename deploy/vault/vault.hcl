# Vault server configuration (single node, integrated Raft storage). Unverified until it has been run once.
# Storage is under /vault/file because the official image gives that folder to the vault user. /vault/data would be owned by root.
# tls_disable is acceptable only on the private compose network. For anything else terminate TLS here or in front of Vault.
ui            = false
disable_mlock = true

storage "raft" {
  path    = "/vault/file"
  node_id = "vault-1"
}

listener "tcp" {
  address         = "0.0.0.0:8200"
  cluster_address = "0.0.0.0:8201"
  tls_disable     = true
}

api_addr     = "http://vault:8200"
cluster_addr = "http://vault:8201"
