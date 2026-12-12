variable "cluster_id" {
  type = string
}

variable "cluster_name" {
  type = string
}

variable "control_plane_count" {
  type    = number
  default = 0
}

variable "worker_count" {
  type    = number
  default = 1
}

variable "control_plane_index_offset" {
  type    = number
  default = 0
}

variable "worker_index_offset" {
  type    = number
  default = 0
}

variable "region_code" {
  type    = string
  default = "onprem-dc1"
}

variable "control_plane_instance_type" {
  type    = string
  default = "baremetal"
}

variable "worker_instance_type" {
  type    = string
  default = "baremetal"
}

variable "disk_gb" {
  type    = number
  default = 50
}

variable "ssh_user" {
  type    = string
  default = "ubuntu"
}

variable "ssh_public_key" {
  type    = string
  default = ""
}

variable "enable_wireguard_firewall" {
  type    = bool
  default = false
}

variable "provider_config" {
  description = "Must include nodes = [{ private_ip = \"192.168.1.10\", public_ip = null, behind_nat = true, ssh_user = \"ubuntu\" }]."
  type        = any
  default     = {}
}
