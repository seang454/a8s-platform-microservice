variable "cluster_id" {
  type = string
}

variable "cluster_name" {
  type = string
}

variable "placement_index" {
  type    = number
  default = 0
}

variable "enable_cloud_nat" {
  type    = bool
  default = true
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
  default = "ap-southeast-1"
}

variable "control_plane_instance_type" {
  type    = string
  default = "t3.medium"
}

variable "worker_instance_type" {
  type    = string
  default = "t3.medium"
}

variable "control_plane_instance_types" {
  type    = list(string)
  default = []
}

variable "worker_instance_types" {
  type    = list(string)
  default = []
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
  type = string
}

variable "enable_wireguard_firewall" {
  type    = bool
  default = false
}

variable "provider_config" {
  type    = any
  default = {}
}

variable "public_ip_nodes" {
  type    = list(string)
  default = []
}
